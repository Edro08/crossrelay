package send

import (
	"bytes"
	"context"
	"errors"
	"io"
	"os"
	"path/filepath"
	"testing"
	"time"

	"github.com/crossrelay/core/internal/relay/domain/model"
)

type stubTrustedPeersStore struct {
	peer *model.TrustedPeer
}

func (s *stubTrustedPeersStore) GetAll(context.Context) ([]model.TrustedPeer, error) {
	if s.peer == nil {
		return nil, nil
	}
	return []model.TrustedPeer{*s.peer}, nil
}

func (s *stubTrustedPeersStore) GetByID(_ context.Context, id string) (*model.TrustedPeer, error) {
	if s.peer == nil || s.peer.ID != id {
		return nil, model.ErrPeerNotFound
	}
	cp := *s.peer
	return &cp, nil
}

func (s *stubTrustedPeersStore) Save(context.Context, model.TrustedPeer) error { return nil }
func (s *stubTrustedPeersStore) Delete(context.Context, string) error           { return nil }
func (s *stubTrustedPeersStore) IsBlocked(context.Context, string) (bool, error) {
	return false, nil
}
func (s *stubTrustedPeersStore) SetBlocked(context.Context, string, bool) error { return nil }

type captureTransmitter struct {
	requestPeerFP string
	streamPeerFP  string
}

func (c *captureTransmitter) Ping(context.Context, model.Peer) (int64, error) { return 1, nil }
func (c *captureTransmitter) InitiatePairing(context.Context, model.Peer, model.Peer) error {
	return nil
}
func (c *captureTransmitter) VerifyPairing(context.Context, model.Peer, string, string) (string, error) {
	return "", nil
}
func (c *captureTransmitter) RequestTransfer(_ context.Context, peer model.Peer, _ string, _ model.TransferManifest) (bool, error) {
	c.requestPeerFP = peer.Fingerprint
	return true, nil
}
func (c *captureTransmitter) StreamFile(_ context.Context, peer model.Peer, _ string, _ string, _ model.FileItem, r io.Reader, _ func(int64)) error {
	c.streamPeerFP = peer.Fingerprint
	_, err := io.Copy(io.Discard, r)
	return err
}

func TestService_Execute_EnforcesPinnedTrustedFingerprint(t *testing.T) {
	tmp := t.TempDir()
	sampleFile := filepath.Join(tmp, "payload.txt")
	if err := os.WriteFile(sampleFile, []byte("hello crossrelay"), 0644); err != nil {
		t.Fatal(err)
	}

	const pinnedFP = "sha256:pinned-cert-fingerprint"
	store := &stubTrustedPeersStore{
		peer: &model.TrustedPeer{
			ID:              "peer-1",
			DeviceName:      "Trusted-PC",
			CertFingerprint: pinnedFP,
			PairingToken:    "valid-token",
		},
	}
	tx := &captureTransmitter{}
	svc := NewService(store, nil, tx, nil)

	target := model.Peer{
		ID:          "peer-1",
		Name:        "Trusted-PC",
		IP:          "192.168.1.50",
		Port:        4242,
		Fingerprint: "sha256:spoofed-beacon-fingerprint",
	}
	if _, err := svc.Execute(context.Background(), target, []string{sampleFile}); err != nil {
		t.Fatalf("Execute failed: %v", err)
	}
	if tx.requestPeerFP != pinnedFP {
		t.Fatalf("RequestTransfer used fingerprint %q, want pinned %q", tx.requestPeerFP, pinnedFP)
	}
	if tx.streamPeerFP != pinnedFP {
		t.Fatalf("StreamFile used fingerprint %q, want pinned %q", tx.streamPeerFP, pinnedFP)
	}
}

func TestCollectUploadEntries_ExpandsDirectoriesAndFiles(t *testing.T) {
	tmp := t.TempDir()

	singleFile := filepath.Join(tmp, "hello.txt")
	if err := os.WriteFile(singleFile, []byte("hello"), 0644); err != nil {
		t.Fatal(err)
	}

	rootDir := filepath.Join(tmp, "MyFolder")
	subDir := filepath.Join(rootDir, "Sub")
	if err := os.MkdirAll(subDir, 0755); err != nil {
		t.Fatal(err)
	}
	fileA := filepath.Join(rootDir, "a.bin")
	fileB := filepath.Join(subDir, "b.bin")
	if err := os.WriteFile(fileA, []byte("1234"), 0644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(fileB, []byte("123456"), 0644); err != nil {
		t.Fatal(err)
	}

	entries := collectUploadEntries([]string{singleFile, rootDir})
	if len(entries) != 3 {
		t.Fatalf("expected 3 entries, got %d", len(entries))
	}

	got := make(map[string]int64, len(entries))
	for _, e := range entries {
		got[e.manifestName] = e.size
	}

	want := map[string]int64{
		"hello.txt":        5,
		"MyFolder/a.bin":   4,
		"MyFolder/Sub/b.bin": 6,
	}
	for name, size := range want {
		if gotSize, ok := got[name]; !ok || gotSize != size {
			t.Errorf("entry %q: got (%v, %d), want (true, %d)", name, ok, gotSize, size)
		}
	}
}

func TestService_PauseAndResumeStream(t *testing.T) {
	svc := NewService(nil, nil, nil, nil)
	svc.SetPaused(true)
	if !svc.IsPaused() {
		t.Fatal("expected service to report paused")
	}

	payload := bytes.Repeat([]byte("CrossRelayStream"), 8192)
	pr := &pausableReader{
		ctx: context.Background(),
		svc: svc,
		r:   bytes.NewReader(payload),
	}

	type readResult struct {
		data []byte
		err  error
	}
	doneCh := make(chan readResult, 1)
	go func() {
		out, err := io.ReadAll(pr)
		doneCh <- readResult{data: out, err: err}
	}()

	select {
	case res := <-doneCh:
		t.Fatalf("expected stream read to block while paused, got %d bytes (err=%v)", len(res.data), res.err)
	case <-time.After(40 * time.Millisecond):
	}

	svc.SetPaused(false)
	if svc.IsPaused() {
		t.Fatal("expected service to report unpaused after resume")
	}

	select {
	case res := <-doneCh:
		if res.err != nil {
			t.Fatalf("unexpected error after resume: %v", res.err)
		}
		if !bytes.Equal(res.data, payload) {
			t.Fatalf("payload mismatch: got %d bytes, want %d bytes", len(res.data), len(payload))
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for stream read after resume")
	}
}

func TestService_CancelPausedStream(t *testing.T) {
	svc := NewService(nil, nil, nil, nil)
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()

	svc.mu.Lock()
	svc.cancelFn = cancel
	svc.mu.Unlock()
	svc.SetPaused(true)

	payload := bytes.Repeat([]byte("CrossRelayCancel"), 4096)
	pr := &pausableReader{
		ctx: ctx,
		svc: svc,
		r:   bytes.NewReader(payload),
	}

	errCh := make(chan error, 1)
	go func() {
		_, err := io.ReadAll(pr)
		errCh <- err
	}()

	select {
	case err := <-errCh:
		t.Fatalf("expected paused stream read to stay blocked before cancel, got %v", err)
	case <-time.After(40 * time.Millisecond):
	}

	svc.CancelCurrent()

	select {
	case err := <-errCh:
		if !errors.Is(err, context.Canceled) {
			t.Fatalf("expected context.Canceled, got %v", err)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for paused stream read to cancel")
	}
}
