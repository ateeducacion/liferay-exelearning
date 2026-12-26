# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/); releases follow the version of the bundled
eXeLearning editor, as the other eXeLearning plugins do.

## [Unreleased]

### Added

- Play supported external videos in place from the widget and the resource preview

### Changed

- Run author and theme scripts in isolated documents with separate activity storage
- Require an editor with isolated previews for editing, including previews opened in another tab
- Reject reserved filename characters such as `?` on new uploads, and on saves unless the current revision already has them

### Fixed

- Download the original project from the package's own download button instead of a copy that cannot be edited
- Show HTML pages embedded inside a package page
- Ask before discarding changes made while the editor is still opening a project
- Read stored filenames containing a question mark even when the portal truncates the forwarded path
- Report the Liferay file size limit when Documents and Media refuses a large package
- Let an activity's own full-screen button work in Firefox and Safari, in the widget and the resource preview
- Limits for the length and the names of the metadata in `content.xml` and for nested folders in a
  package, well above real courses
- The resource list and the page of a resource still work when its stored package is over a limit
- File names in error messages, titles in the widget configuration and the version in the page of a
  resource are escaped

## [4.0.5] - 2026-10-20

First release, bundling eXeLearning editor v4.0.5. Implements
[exelearning/exelearning#2575](https://github.com/exelearning/exelearning/issues/2575).

### Added

- `.elpx` import with server-side validation of untrusted packages (path rules, forbidden file
  types, duplicates, size, entry count and compression-ratio limits, hardened XML parsing).
- Storage in Documents and Media with versions, metadata as hidden custom fields and Liferay
  permissions; per-site eXeLearning folder.
- Site Administration › Content & Data › eXeLearning: Documents and Media style cards with the
  package screenshot, list view, search, upload, resource page with preview and versions,
  publish/unpublish, download, permissions and delete.
- Atomic publication of a chosen version and a reusable *eXeLearning* widget with stable references.
- Sandboxed content delivery through signed, expiring URLs (`/o/exelearning-content`).
- Embedded eXeLearning editor v4.0.5 (`/o/exelearning-editor`) with the official postMessage
  protocol, optimistic concurrency and server-confirmed saves.
- REST API `/o/exelearning/v1`, system settings, English and Spanish translations.
- Docker Compose development stack (PostgreSQL 18), Makefile, demo seed, CI with 90 % coverage
  gates, Playwright integration and E2E suites, release packaging.
