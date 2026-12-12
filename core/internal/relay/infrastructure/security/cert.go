package security

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/hex"
	"encoding/pem"
	"fmt"
	"math/big"
	"net"
	"os"
	"path/filepath"
	"strings"
	"time"

	"github.com/crossrelay/core/internal/relay/domain/model"
)

const (
	nodeCertFileName       = "core_node_cert.pem"
	nodeKeyFileName        = "core_node_key.pem"
	ephemeralCertValidity  = 365 * 24 * time.Hour
	persistentCertValidity = 10 * 365 * 24 * time.Hour
	certRenewMargin        = 30 * 24 * time.Hour
)

// CertManager holds the node's TLS 1.3 certificate and its SHA-256 fingerprint.
type CertManager struct {
	Certificate *tls.Certificate
	Fingerprint string // SHA-256 fingerprint formatted as "sha256:abcd..."
}

// FingerprintFromDER computes the canonical "sha256:<hex>" fingerprint for a DER certificate.
func FingerprintFromDER(der []byte) string {
	fpSum := sha256.Sum256(der)
	return "sha256:" + hex.EncodeToString(fpSum[:])
}

func generateSelfSignedCert(deviceName string, validity time.Duration) (tls.Certificate, []byte, *ecdsa.PrivateKey, error) {
	priv, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		return tls.Certificate{}, nil, nil, fmt.Errorf("failed to generate ecdsa key: %w", err)
	}

	serialNumberLimit := new(big.Int).Lsh(big.NewInt(1), 128)
	serialNumber, err := rand.Int(rand.Reader, serialNumberLimit)
	if err != nil {
		return tls.Certificate{}, nil, nil, fmt.Errorf("failed to generate serial number: %w", err)
	}

	template := x509.Certificate{
		SerialNumber: serialNumber,
		Subject: pkix.Name{
			CommonName:   fmt.Sprintf("CrossRelay-%s", deviceName),
			Organization: []string{"CrossRelay"},
		},
		NotBefore:             time.Now().Add(-1 * time.Hour),
		NotAfter:              time.Now().Add(validity),
		KeyUsage:              x509.KeyUsageKeyEncipherment | x509.KeyUsageDigitalSignature,
		ExtKeyUsage:           []x509.ExtKeyUsage{x509.ExtKeyUsageServerAuth, x509.ExtKeyUsageClientAuth},
		BasicConstraintsValid: true,
		IPAddresses:           []net.IP{net.ParseIP("127.0.0.1"), net.IPv4zero},
	}

	derBytes, err := x509.CreateCertificate(rand.Reader, &template, &template, &priv.PublicKey, priv)
	if err != nil {
		return tls.Certificate{}, nil, nil, fmt.Errorf("failed to create certificate: %w", err)
	}

	leaf, err := x509.ParseCertificate(derBytes)
	if err != nil {
		return tls.Certificate{}, nil, nil, fmt.Errorf("failed to parse generated certificate: %w", err)
	}

	tlsCert := tls.Certificate{
		Certificate: [][]byte{derBytes},
		PrivateKey:  priv,
		Leaf:        leaf,
	}
	return tlsCert, derBytes, priv, nil
}

// GenerateEphemeralCertificate creates a self-signed X.509 ECDSA P-256 cert in-memory.
func GenerateEphemeralCertificate(deviceName string) (*CertManager, error) {
	tlsCert, derBytes, _, err := generateSelfSignedCert(deviceName, ephemeralCertValidity)
	if err != nil {
		return nil, err
	}
	return &CertManager{
		Certificate: &tlsCert,
		Fingerprint: FingerprintFromDER(derBytes),
	}, nil
}

// LoadOrCreateCertificate loads the node's persisted TLS certificate and private key from dataDir,
// or creates and atomically persists a new persistent X.509 ECDSA P-256 identity when missing,
// corrupt, mismatched, or nearing expiration.
func LoadOrCreateCertificate(dataDir, deviceName string) (*CertManager, error) {
	if strings.TrimSpace(dataDir) == "" {
		return GenerateEphemeralCertificate(deviceName)
	}
	if err := os.MkdirAll(dataDir, 0755); err != nil {
		return nil, fmt.Errorf("failed to create cert directory: %w", err)
	}

	certPath := filepath.Join(dataDir, nodeCertFileName)
	keyPath := filepath.Join(dataDir, nodeKeyFileName)

	if cm, err := loadPersistentCertificate(certPath, keyPath, time.Now()); err == nil {
		return cm, nil
	}

	tlsCert, derBytes, priv, err := generateSelfSignedCert(deviceName, persistentCertValidity)
	if err != nil {
		return nil, err
	}

	certPEM := pem.EncodeToMemory(&pem.Block{
		Type:  "CERTIFICATE",
		Bytes: derBytes,
	})
	keyDER, err := x509.MarshalPKCS8PrivateKey(priv)
	if err != nil {
		return nil, fmt.Errorf("failed to marshal private key: %w", err)
	}
	keyPEM := pem.EncodeToMemory(&pem.Block{
		Type:  "PRIVATE KEY",
		Bytes: keyDER,
	})

	if err := writeFileAtomic(keyPath, keyPEM, 0600); err != nil {
		return nil, fmt.Errorf("failed to persist private key: %w", err)
	}
	if err := writeFileAtomic(certPath, certPEM, 0644); err != nil {
		return nil, fmt.Errorf("failed to persist certificate: %w", err)
	}

	return &CertManager{
		Certificate: &tlsCert,
		Fingerprint: FingerprintFromDER(derBytes),
	}, nil
}

func loadPersistentCertificate(certPath, keyPath string, now time.Time) (*CertManager, error) {
	certPEM, err := os.ReadFile(certPath)
	if err != nil {
		return nil, err
	}
	keyPEM, err := os.ReadFile(keyPath)
	if err != nil {
		return nil, err
	}

	tlsCert, err := tls.X509KeyPair(certPEM, keyPEM)
	if err != nil {
		return nil, err
	}
	if len(tlsCert.Certificate) == 0 {
		return nil, fmt.Errorf("empty certificate chain")
	}

	leaf, err := x509.ParseCertificate(tlsCert.Certificate[0])
	if err != nil {
		return nil, err
	}
	if now.Before(leaf.NotBefore) || leaf.NotAfter.Sub(now) <= certRenewMargin {
		return nil, fmt.Errorf("certificate outside valid renewal window")
	}
	tlsCert.Leaf = leaf

	return &CertManager{
		Certificate: &tlsCert,
		Fingerprint: FingerprintFromDER(tlsCert.Certificate[0]),
	}, nil
}

func writeFileAtomic(path string, data []byte, perm os.FileMode) error {
	dir := filepath.Dir(path)
	tmpFile, err := os.CreateTemp(dir, filepath.Base(path)+".tmp-*")
	if err != nil {
		return err
	}
	tmpPath := tmpFile.Name()
	cleanup := true
	defer func() {
		if cleanup {
			_ = tmpFile.Close()
			_ = os.Remove(tmpPath)
		}
	}()

	if err := tmpFile.Chmod(perm); err != nil {
		return err
	}
	if _, err := tmpFile.Write(data); err != nil {
		return err
	}
	if err := tmpFile.Sync(); err != nil {
		return err
	}
	if err := tmpFile.Close(); err != nil {
		return err
	}
	if err := os.Rename(tmpPath, path); err != nil {
		return err
	}
	cleanup = false
	return nil
}

// ServerTLSConfig creates a strictly TLS 1.3 server config
func (cm *CertManager) ServerTLSConfig() *tls.Config {
	return &tls.Config{
		Certificates: []tls.Certificate{*cm.Certificate},
		MinVersion:   tls.VersionTLS13,
		MaxVersion:   tls.VersionTLS13,
	}
}

// ClientTLSConfig creates a TLS 1.3 client config that pins the peer's expected SHA-256 fingerprint
func ClientTLSConfig(expectedFingerprint string) *tls.Config {
	expected := strings.TrimSpace(expectedFingerprint)
	return &tls.Config{
		MinVersion:         tls.VersionTLS13,
		MaxVersion:         tls.VersionTLS13,
		InsecureSkipVerify: true, // We do custom certificate pinning via VerifyPeerCertificate
		VerifyPeerCertificate: func(rawCerts [][]byte, verifiedChains [][]*x509.Certificate) error {
			if len(rawCerts) == 0 {
				return fmt.Errorf("no peer certificates provided")
			}
			actualFP := FingerprintFromDER(rawCerts[0])
			if expected != "" && !strings.EqualFold(actualFP, expected) {
				return fmt.Errorf("%w: expected %s, got %s", model.ErrCertFingerprintMismatch, expected, actualFP)
			}
			return nil
		},
	}
}
