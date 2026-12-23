package client

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"net/http/httptest"
	"net/url"
	"testing"
	"time"

	"k8s.io/client-go/rest"
	"k8s.io/client-go/tools/remotecommand"
	utilexec "k8s.io/client-go/util/exec"
)

// The reason must survive the context each call wraps around the server's error.
func TestErrorReason_IsTheServersReason(t *testing.T) {
	for reason, code := range map[string]int{
		"NotFound":  http.StatusNotFound,
		"Conflict":  http.StatusConflict,
		"Forbidden": http.StatusForbidden,
	} {
		t.Run(reason, func(t *testing.T) {
			server := httptest.NewTLSServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
				w.Header().Set("Content-Type", "application/json")
				w.WriteHeader(code)
				_, _ = fmt.Fprintf(w, `{"kind":"Status","apiVersion":"v1","status":"Failure","reason":%q,"code":%d}`, reason, code)
			}))
			defer server.Close()
			c, err := NewClient(tlsKubeconfig(server))
			if err != nil {
				t.Fatalf("NewClient() error = %v", err)
			}

			_, err = c.PatchResource(DeploymentsResource(), "default", "web", `{"spec":{}}`)

			if got := ErrorReason(err); got != reason {
				t.Errorf("ErrorReason(%v) = %q, want %q", err, got, reason)
			}
		})
	}
}

func TestErrorReason_IsEmptyWithoutAnAnswerFromTheServer(t *testing.T) {
	if got := ErrorReason(errors.New("dial tcp: connection refused")); got != "" {
		t.Errorf("ErrorReason() = %q, want none", got)
	}
}

func TestStartExecSession_ReportsACommandTheContainerCannotRun(t *testing.T) {
	exited := func(code int) error {
		return utilexec.CodeExitError{Err: fmt.Errorf("command terminated with exit code %d", code), Code: code}
	}
	tests := []struct {
		name     string
		err      error
		notFound bool
	}{
		{"containerd", errors.New(`Internal error occurred: failed to exec in container: failed to start exec "1f": OCI runtime exec failed: exec failed: unable to start container process: exec: "/bin/bash": stat /bin/bash: no such file or directory: unknown`), true},
		{"not in PATH", errors.New(`exec: "bash": executable file not found in $PATH`), true},
		{"exit code 126", exited(126), true},
		{"exit code 127", exited(127), true},
		{"exit code 1", exited(1), false},
		{"lost connection", errors.New("error dialing backend: 403 Forbidden"), false},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			c := newOfflineClient(t)
			c.executorFactory = func(*rest.Config, string, *url.URL) (remotecommand.Executor, error) {
				return &mockExecutor{
					streamFunc: func(context.Context, remotecommand.StreamOptions) error { return tt.err },
				}, nil
			}
			cb := &mockExecCallback{}

			if _, err := c.StartExecSession("default", "pod-1", "c", "/bin/bash", true, cb); err != nil {
				t.Fatalf("StartExecSession() error = %v", err)
			}
			for deadline := time.Now().Add(2 * time.Second); !cb.isDone(); time.Sleep(time.Millisecond) {
				if time.Now().After(deadline) {
					t.Fatal("OnDone was never delivered")
				}
			}

			cb.mu.Lock()
			defer cb.mu.Unlock()
			if cb.notFound != tt.notFound {
				t.Errorf("command reported as not found = %v, want %v", cb.notFound, tt.notFound)
			}
			if reported := len(cb.errors) == 1; reported == tt.notFound {
				t.Errorf("errors = %q", cb.errors)
			}
		})
	}
}
