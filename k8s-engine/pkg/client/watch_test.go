package client

import (
	"fmt"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"testing"
	"time"
)

type recordingWatchCallback struct {
	mu     sync.Mutex
	events []string
	errors []string
	done   chan struct{}
	once   sync.Once
}

func newRecordingWatchCallback() *recordingWatchCallback {
	return &recordingWatchCallback{done: make(chan struct{})}
}

func (m *recordingWatchCallback) OnEvent(eventType, objectJSON string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.events = append(m.events, eventType+" "+objectJSON)
}

func (m *recordingWatchCallback) OnError(err string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.errors = append(m.errors, err)
}

func (m *recordingWatchCallback) OnDone() { m.once.Do(func() { close(m.done) }) }

func (m *recordingWatchCallback) waitDone(t *testing.T, within time.Duration) {
	t.Helper()
	select {
	case <-m.done:
	case <-time.After(within):
		t.Fatalf("OnDone not delivered within %v", within)
	}
}

func watchServer(t *testing.T, body string, requests *[]string) *httptest.Server {
	t.Helper()
	var mu sync.Mutex
	return httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		mu.Lock()
		*requests = append(*requests, r.URL.Path+"?"+r.URL.RawQuery)
		mu.Unlock()
		w.Header().Set("Content-Type", "application/json")
		_, _ = fmt.Fprint(w, body)
	}))
}

func TestStartWatch_NilCallbackIsRejected(t *testing.T) {
	c := &Client{timeout: defaultTimeout}
	if _, err := c.StartWatch(PodsResource(), "", "1", nil); err == nil {
		t.Fatal("StartWatch(nil callback) error = nil, want an error")
	}
}

// Events keep their type, lose managedFields, and the request resumes from the given
// version with bookmarks enabled. The stream ending is a normal OnDone, not an error.
func TestStartWatch_DeliversEventsAndResumesFromVersion(t *testing.T) {
	body := strings.Join([]string{
		`{"type":"ADDED","object":{"apiVersion":"v1","kind":"Pod","metadata":{"name":"a","namespace":"web","resourceVersion":"11","managedFields":[{"manager":"x"}]}}}`,
		`{"type":"BOOKMARK","object":{"apiVersion":"v1","kind":"Pod","metadata":{"resourceVersion":"12"}}}`,
		`{"type":"DELETED","object":{"apiVersion":"v1","kind":"Pod","metadata":{"name":"a","namespace":"web","resourceVersion":"13"}}}`,
	}, "\n") + "\n"
	var requests []string
	server := watchServer(t, body, &requests)
	defer server.Close()
	c := newTestClientWithTimeout(t, server.URL, defaultTimeout)

	cb := newRecordingWatchCallback()
	if _, err := c.StartWatch(PodsResource(), "web", "10", cb); err != nil {
		t.Fatalf("StartWatch() error = %v", err)
	}
	cb.waitDone(t, 5*time.Second)

	if len(cb.errors) != 0 {
		t.Fatalf("OnError = %v", cb.errors)
	}
	if len(cb.events) != 3 {
		t.Fatalf("got %d events, want 3: %v", len(cb.events), cb.events)
	}
	for i, prefix := range []string{"ADDED ", "BOOKMARK ", "DELETED "} {
		if !strings.HasPrefix(cb.events[i], prefix) {
			t.Errorf("event %d = %q, want prefix %q", i, cb.events[i], prefix)
		}
	}
	if strings.Contains(cb.events[0], "managedFields") {
		t.Errorf("managedFields were not stripped: %s", cb.events[0])
	}
	request := requests[0]
	for _, want := range []string{"/namespaces/web/pods", "watch=true", "resourceVersion=10", "allowWatchBookmarks=true"} {
		if !strings.Contains(request, want) {
			t.Errorf("request %q does not contain %q", request, want)
		}
	}
}

// An expired resource version arrives as an ERROR event; it must surface as OnError so
// the caller relists.
func TestStartWatch_ReportsServerError(t *testing.T) {
	body := `{"type":"ERROR","object":{"kind":"Status","apiVersion":"v1","status":"Failure","message":"too old resource version: 1 (500)","reason":"Expired","code":410}}` + "\n"
	var requests []string
	server := watchServer(t, body, &requests)
	defer server.Close()
	c := newTestClientWithTimeout(t, server.URL, defaultTimeout)

	cb := newRecordingWatchCallback()
	if _, err := c.StartWatch(PodsResource(), "", "1", cb); err != nil {
		t.Fatalf("StartWatch() error = %v", err)
	}
	cb.waitDone(t, 5*time.Second)

	if len(cb.errors) != 1 || !strings.Contains(cb.errors[0], "too old resource version") {
		t.Fatalf("OnError = %v, want the expiry", cb.errors)
	}
	if len(cb.events) != 0 {
		t.Errorf("events = %v, want none", cb.events)
	}
}

// A watch is open-ended: the client request timeout must not cut it off, and Cancel
// must end it without reporting an error.
func TestStartWatch_OutlivesClientTimeoutAndCancels(t *testing.T) {
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		flusher, _ := w.(http.Flusher)
		w.WriteHeader(http.StatusOK)
		flusher.Flush()
		select {
		case <-r.Context().Done():
		case <-time.After(5 * time.Second):
		}
	}))
	defer server.Close()
	c := newTestClientWithTimeout(t, server.URL, 100*time.Millisecond)

	cb := newRecordingWatchCallback()
	w, err := c.StartWatch(PodsResource(), "", "1", cb)
	if err != nil {
		t.Fatalf("StartWatch() error = %v", err)
	}
	select {
	case <-cb.done:
		t.Fatal("the watch ended on its own; the client timeout cut it off")
	case <-time.After(400 * time.Millisecond):
	}
	w.Cancel()
	w.Cancel()
	cb.waitDone(t, 2*time.Second)
	if len(cb.errors) != 0 {
		t.Errorf("OnError = %v, want none for Cancel", cb.errors)
	}
}
