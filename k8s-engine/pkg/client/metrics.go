package client

import (
	"context"
	"fmt"
	"net/url"
)

const metricsBasePath = "/apis/metrics.k8s.io/v1beta1"

// TopPodJSON returns the metrics.k8s.io PodMetrics object for a single pod.
//
// This is one PodMetrics object, not a PodMetricsList, matching what the API
// server returns for a named resource.
func (c *Client) TopPodJSON(namespace, podName string) (string, error) {
	if c == nil || c.clientset == nil {
		return "", fmt.Errorf("client is not configured")
	}
	if namespace == "" || podName == "" {
		return "", fmt.Errorf("namespace and podName are required")
	}

	path := metricsBasePath + "/namespaces/" + url.PathEscape(namespace) +
		"/pods/" + url.PathEscape(podName)

	data, err := c.rawMetrics(path)
	if err != nil {
		return "", fmt.Errorf("fetching metrics for pod %q: %w", podName, err)
	}
	return data, nil
}

// rawMetrics performs a raw GET against the metrics API.
//
// metrics.k8s.io exposes exactly two resources, "pods" and "nodes", in both
// v1beta1 and the older v1alpha1, so there is no alternate resource name to
// fall back to. A 404 here means the metrics API is not served at all, which is
// the normal state of a cluster without metrics-server, and is reported as-is
// rather than retried.
func (c *Client) rawMetrics(path string) (string, error) {
	ctx, cancel := context.WithTimeout(context.Background(), c.timeout)
	defer cancel()

	data, err := c.clientset.Discovery().RESTClient().Get().AbsPath(path).Do(ctx).Raw()
	if err != nil {
		return "", err
	}
	return string(data), nil
}
