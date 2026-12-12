package http_test

import (
	"context"
	"crypto/tls"
	"encoding/json"
	"errors"
	"net"
	"net/http"
	"os"
	"sync"
	"testing"
	"time"

	"github.com/crossrelay/core/cmd/app"
	"github.com/crossrelay/core/internal/relay/domain/model"
	transport "github.com/crossrelay/core/internal/relay/infrastructure/handler/http"
	"github.com/crossrelay/core/internal/relay/infrastructure/security"
)

func TestServerPingOverTLS13(t *testing.T) {
	tempDir, err := os.MkdirTemp("", "crossrelay_test_*")
	if err != nil {
		t.Fatal(err)
	}
	defer os.RemoveAll(tempDir)

	ctx := context.Background()
	container, err := app.NewContainer(ctx, tempDir, "Test-Node", nil)
	if err != nil {
		t.Fatalf("failed to create container: %v", err)
	}

	testPort := 42429
	if err := container.Server.Start(testPort); err != nil {
		t.Fatalf("failed to start server: %v", err)
	}
	defer container.Server.Stop()

	// Wait 50ms for listener to be active
	time.Sleep(50 * time.Millisecond)

	// TLS 1.3 client connecting to server
	client := &http.Client{
		Transport: &http.Transport{
			TLSClientConfig: &tls.Config{
				InsecureSkipVerify: true,
				MinVersion:         tls.VersionTLS13,
			},
		},
	}

	resp, err := client.Get("https://127.0.0.1:42429/api/v1/ping")
	if err != nil {
		t.Fatalf("GET /ping failed: %v", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected 200 OK, got: %d", resp.StatusCode)
	}

	if resp.TLS == nil || resp.TLS.Version != tls.VersionTLS13 {
		t.Fatalf("expected TLS 1.3 handshake, got: %x", resp.TLS.Version)
	}

	var pingResp transport.PingResponse
	if err := json.NewDecoder(resp.Body).Decode(&pingResp); err != nil {
		t.Fatalf("failed to decode ping json: %v", err)
	}

	if pingResp.Status != "ready" {
		t.Fatalf("expected status 'ready', got: %s", pingResp.Status)
	}
}

type pipeAddr string

func (a pipeAddr) Network() string { return "pipe" }
func (a pipeAddr) String() string  { return string(a) }

type pipeListener struct {
	conns  chan net.Conn
	closed chan struct{}
	once   sync.Once
}

func newPipeListener() *pipeListener {
	return &pipeListener{
		conns:  make(chan net.Conn, 4),
		closed: make(chan struct{}),
	}
}

func (l *pipeListener) Accept() (net.Conn, error) {
	select {
	case c := <-l.conns:
		return c, nil
	case <-l.closed:
		return nil, net.ErrClosed
	}
}

func (l *pipeListener) Close() error {
	l.once.Do(func() {
		close(l.closed)
	})
	return nil
}

func (l *pipeListener) Addr() net.Addr {
	return pipeAddr("crossrelay-pipe")
}

func (l *pipeListener) DialContext(ctx context.Context, _, _ string) (net.Conn, error) {
	srvConn, cliConn := net.Pipe()
	select {
	case l.conns <- srvConn:
		return cliConn, nil
	case <-l.closed:
		_ = srvConn.Close()
		_ = cliConn.Close()
		return nil, net.ErrClosed
	case <-ctx.Done():
		_ = srvConn.Close()
		_ = cliConn.Close()
		return nil, ctx.Err()
	}
}

func doPinnedPing(t *testing.T, ln *pipeListener, expectedFP string) error {
	t.Helper()
	client := &http.Client{
		Transport: &http.Transport{
			DialContext:     ln.DialContext,
			TLSClientConfig: security.ClientTLSConfig(expectedFP),
		},
	}
	resp, err := client.Get("https://peer.local/api/v1/ping")
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected 200 OK, got %d", resp.StatusCode)
	}
	if resp.TLS == nil || resp.TLS.Version != tls.VersionTLS13 {
		t.Fatalf("expected TLS 1.3 connection, got %v", resp.TLS)
	}
	return nil
}

func startPingServer(c *app.Container) (*pipeListener, *http.Server) {
	ln := newPipeListener()
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/v1/ping", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(transport.PingResponse{
			Status:      "ready",
			Fingerprint: c.CertManager.Fingerprint,
		})
	})
	srv := &http.Server{
		Handler:           mux,
		ReadHeaderTimeout: 200 * time.Millisecond,
	}
	go func() {
		_ = srv.Serve(tls.NewListener(ln, c.CertManager.ServerTLSConfig()))
	}()
	return ln, srv
}

func TestContainerRestartPreservesFingerprintAndPinning(t *testing.T) {
	tempDir := t.TempDir()
	ctx := context.Background()

	c1, err := app.NewContainer(ctx, tempDir, "Restart-Node", nil)
	if err != nil {
		t.Fatalf("failed to create first container: %v", err)
	}
	fp1 := c1.CertManager.Fingerprint

	ln1, srv1 := startPingServer(c1)
	if err := doPinnedPing(t, ln1, fp1); err != nil {
		_ = srv1.Close()
		t.Fatalf("first pinned Ping failed: %v", err)
	}
	_ = srv1.Close()

	c2, err := app.NewContainer(ctx, tempDir, "Restart-Node", nil)
	if err != nil {
		t.Fatalf("failed to create second container: %v", err)
	}
	if c2.CertManager.Fingerprint != fp1 {
		t.Fatalf("fingerprint changed across container restart: got %s, want %s", c2.CertManager.Fingerprint, fp1)
	}

	ln2, srv2 := startPingServer(c2)
	defer srv2.Close()

	if err := doPinnedPing(t, ln2, fp1); err != nil {
		t.Fatalf("pinned Ping failed after restart with original fingerprint: %v", err)
	}

	wrongErr := doPinnedPing(t, ln2, "sha256:0000000000000000000000000000000000000000000000000000000000000000")
	if wrongErr == nil {
		t.Fatal("expected ping with mismatched fingerprint to fail")
	}
	if !errors.Is(wrongErr, model.ErrCertFingerprintMismatch) {
		t.Fatalf("expected ErrCertFingerprintMismatch, got %v", wrongErr)
	}
}
