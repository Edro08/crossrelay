package security

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/pem"
	"errors"
	"io"
	"math/big"
	"net"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"testing"
	"time"

	"github.com/crossrelay/core/internal/relay/domain/model"
)

func TestLoadOrCreateCertificate_PersistsAcrossRestarts(t *testing.T) {
	dir := t.TempDir()

	cm1, err := LoadOrCreateCertificate(dir, "Test-Node")
	if err != nil {
		t.Fatalf("first LoadOrCreateCertificate failed: %v", err)
	}
	if cm1.Certificate == nil || cm1.Certificate.Leaf == nil {
		t.Fatal("expected parsed leaf certificate on first load")
	}
	if !strings.HasPrefix(cm1.Fingerprint, "sha256:") {
		t.Fatalf("unexpected fingerprint format: %q", cm1.Fingerprint)
	}

	certPath := filepath.Join(dir, nodeCertFileName)
	keyPath := filepath.Join(dir, nodeKeyFileName)
	if _, err := os.Stat(certPath); err != nil {
		t.Fatalf("expected persisted cert file %s: %v", certPath, err)
	}
	if _, err := os.Stat(keyPath); err != nil {
		t.Fatalf("expected persisted key file %s: %v", keyPath, err)
	}

	cm2, err := LoadOrCreateCertificate(dir, "Test-Node")
	if err != nil {
		t.Fatalf("second LoadOrCreateCertificate failed: %v", err)
	}
	if cm2.Fingerprint != cm1.Fingerprint {
		t.Fatalf("fingerprint changed across restart: got %s, want %s", cm2.Fingerprint, cm1.Fingerprint)
	}
	if cm2.Certificate.Leaf.SerialNumber.Cmp(cm1.Certificate.Leaf.SerialNumber) != 0 {
		t.Fatalf("certificate serial changed across restart: got %v, want %v", cm2.Certificate.Leaf.SerialNumber, cm1.Certificate.Leaf.SerialNumber)
	}
}

func TestLoadOrCreateCertificate_RegeneratesWhenCorrupt(t *testing.T) {
	dir := t.TempDir()

	if err := os.WriteFile(filepath.Join(dir, nodeCertFileName), []byte("corrupt-cert"), 0644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, nodeKeyFileName), []byte("corrupt-key"), 0600); err != nil {
		t.Fatal(err)
	}

	cm1, err := LoadOrCreateCertificate(dir, "Recover-Node")
	if err != nil {
		t.Fatalf("LoadOrCreateCertificate after corruption failed: %v", err)
	}

	cm2, err := LoadOrCreateCertificate(dir, "Recover-Node")
	if err != nil {
		t.Fatalf("reload after recovery failed: %v", err)
	}
	if cm2.Fingerprint != cm1.Fingerprint {
		t.Fatalf("expected regenerated fingerprint to persist: got %s, want %s", cm2.Fingerprint, cm1.Fingerprint)
	}
}

func TestLoadOrCreateCertificate_RegeneratesWhenExpiringSoon(t *testing.T) {
	dir := t.TempDir()

	priv, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		t.Fatal(err)
	}
	template := x509.Certificate{
		SerialNumber:          big.NewInt(42),
		Subject:               pkix.Name{CommonName: "Expiring-Node"},
		NotBefore:             time.Now().Add(-24 * time.Hour),
		NotAfter:              time.Now().Add(48 * time.Hour), // Within 30-day renewal margin
		KeyUsage:              x509.KeyUsageKeyEncipherment | x509.KeyUsageDigitalSignature,
		ExtKeyUsage:           []x509.ExtKeyUsage{x509.ExtKeyUsageServerAuth, x509.ExtKeyUsageClientAuth},
		BasicConstraintsValid: true,
	}
	derBytes, err := x509.CreateCertificate(rand.Reader, &template, &template, &priv.PublicKey, priv)
	if err != nil {
		t.Fatal(err)
	}
	oldFP := FingerprintFromDER(derBytes)

	keyDER, err := x509.MarshalPKCS8PrivateKey(priv)
	if err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, nodeCertFileName), pem.EncodeToMemory(&pem.Block{Type: "CERTIFICATE", Bytes: derBytes}), 0644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, nodeKeyFileName), pem.EncodeToMemory(&pem.Block{Type: "PRIVATE KEY", Bytes: keyDER}), 0600); err != nil {
		t.Fatal(err)
	}

	cm, err := LoadOrCreateCertificate(dir, "Expiring-Node")
	if err != nil {
		t.Fatalf("LoadOrCreateCertificate on expiring cert failed: %v", err)
	}
	if cm.Fingerprint == oldFP {
		t.Fatalf("expected expiring certificate to rotate, kept %s", oldFP)
	}
	if cm.Certificate.Leaf.NotAfter.Sub(time.Now()) < 365*24*time.Hour {
		t.Fatalf("expected renewed certificate validity > 1 year, got %v", cm.Certificate.Leaf.NotAfter)
	}
}

type memAddr string

func (a memAddr) Network() string { return "mem" }
func (a memAddr) String() string  { return string(a) }

type memQueue struct {
	mu     sync.Mutex
	cond   *sync.Cond
	buf    []byte
	closed bool
}

func newMemQueue() *memQueue {
	q := &memQueue{}
	q.cond = sync.NewCond(&q.mu)
	return q
}

func (q *memQueue) write(p []byte) (int, error) {
	q.mu.Lock()
	defer q.mu.Unlock()
	if q.closed {
		return 0, net.ErrClosed
	}
	q.buf = append(q.buf, p...)
	q.cond.Broadcast()
	return len(p), nil
}

func (q *memQueue) read(p []byte) (int, error) {
	q.mu.Lock()
	defer q.mu.Unlock()
	for len(q.buf) == 0 {
		if q.closed {
			return 0, io.EOF
		}
		q.cond.Wait()
	}
	n := copy(p, q.buf)
	q.buf = q.buf[n:]
	return n, nil
}

func (q *memQueue) close() {
	q.mu.Lock()
	q.closed = true
	q.cond.Broadcast()
	q.mu.Unlock()
}

type memConn struct {
	rx *memQueue
	tx *memQueue
}

func newMemPipe() (net.Conn, net.Conn) {
	a2b := newMemQueue()
	b2a := newMemQueue()
	return &memConn{rx: b2a, tx: a2b}, &memConn{rx: a2b, tx: b2a}
}

func (c *memConn) Read(p []byte) (int, error)         { return c.rx.read(p) }
func (c *memConn) Write(p []byte) (int, error)        { return c.tx.write(p) }
func (c *memConn) Close() error                       { c.tx.close(); c.rx.close(); return nil }
func (c *memConn) LocalAddr() net.Addr                { return memAddr("local") }
func (c *memConn) RemoteAddr() net.Addr               { return memAddr("remote") }
func (c *memConn) SetDeadline(_ time.Time) error      { return nil }
func (c *memConn) SetReadDeadline(_ time.Time) error  { return nil }
func (c *memConn) SetWriteDeadline(_ time.Time) error { return nil }

func TestClientTLSConfig_Pinning(t *testing.T) {
	cm, err := LoadOrCreateCertificate(t.TempDir(), "Pin-Server")
	if err != nil {
		t.Fatal(err)
	}

	handshake := func(expectedFP string) (uint16, error) {
		serverRaw, clientRaw := newMemPipe()
		srvDone := make(chan struct{})

		go func() {
			defer close(srvDone)
			srvConn := tls.Server(serverRaw, cm.ServerTLSConfig())
			defer srvConn.Close()
			if err := srvConn.Handshake(); err == nil {
				_, _ = io.Copy(io.Discard, srvConn)
			}
		}()

		clientConn := tls.Client(clientRaw, ClientTLSConfig(expectedFP))
		clientErr := clientConn.Handshake()
		ver := clientConn.ConnectionState().Version
		_ = clientConn.Close()
		<-srvDone
		return ver, clientErr
	}

	// Exact and case-insensitive fingerprints should succeed
	for _, fp := range []string{cm.Fingerprint, strings.ToUpper(cm.Fingerprint)} {
		ver, dialErr := handshake(fp)
		if dialErr != nil {
			t.Fatalf("expected pinned TLS handshake to succeed for %q: %v", fp, dialErr)
		}
		if ver != tls.VersionTLS13 {
			t.Fatalf("expected TLS 1.3 handshake, got 0x%x", ver)
		}
	}

	// Mismatched fingerprint must be rejected with ErrCertFingerprintMismatch
	_, dialErr := handshake("sha256:0000000000000000000000000000000000000000000000000000000000000000")
	if dialErr == nil {
		t.Fatal("expected TLS handshake with wrong fingerprint to fail")
	}
	if !errors.Is(dialErr, model.ErrCertFingerprintMismatch) {
		t.Fatalf("expected ErrCertFingerprintMismatch, got: %v", dialErr)
	}
}
