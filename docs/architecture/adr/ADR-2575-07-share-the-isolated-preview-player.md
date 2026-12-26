---
id: ADR-2575-07
title: "Share the isolated preview player across both OSGi bundles"
status: Proposed
date: 2026-12-19
tracking_issue: 2575
deciders: []
reviewers: []
related:
  prs: []
  changes: []
  adrs: ["ADR-2575-03", "ADR-2575-04"]
supersedes: []
superseded_by: []
---

# ADR-2575-07 — Share the isolated preview player across both OSGi bundles

## Context

The portal already streams signed files. Some external providers require a normal browser
origin, while course scripts must remain isolated in the widget, manager and editor previews.

## Decision

Keep the native Java servlet, revision URLs and byte ranges. Share the editor's external media
host, child, manifest and verifier. Check the build hash and compare the files in both JARs.
The web bundle works independently of editor availability.

The servlet inserts the child script before course scripts by reading at most 8 KiB of the
HTML prologue, preserving the remaining bytes and the stored export. The portal observes only
the two course iframe classes. The shared host places an approved player over its slot on
request and handles scrolling, navigation and removal. Editor previews use the editor's
own shell and player.

This revises the browser policy of ADR-2575-03. Drop popup permissions, suppress referrers
and limit document fetches to the signed directory. Keep an opaque origin in both the iframe
and response. Provide activity storage only within the document.

## Consequences

- Published courses continue to work if the editor is absent or predates isolated previews.
  Editing requires a compatible bundle. Release both JARs together.
- A storage availability check can succeed. Tests verify that course and portal values stay
  separate and that document-local values disappear after navigation.
- A supported provider may receive playback data. Course scripts can also send data through
  allowed external resources. See [SECURITY.md](../../../SECURITY.md).
