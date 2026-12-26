# Security Policy

## Supported versions

Only the latest release receives security fixes.

| Version | Supported |
| --- | --- |
| Latest | Yes |
| Older | No |

## Reporting a vulnerability

Please report vulnerabilities privately:

- **Preferred:** [GitHub private vulnerability reporting](https://github.com/exelearning/liferay-exelearning/security/advisories/new)
  for this repository.
- **Alternative:** e-mail `ate.educacion@gobiernodecanarias.org`.

Do not disclose details in public issues. You will receive an acknowledgment within 3 working days;
confirmed issues are fixed as a priority and announced in the release notes.

## Security model

eXeLearning packages are authored content and may contain arbitrary HTML and JavaScript. The
integration treats every uploaded or edited package as **untrusted**.

### Package validation (server)

Before a package is stored, `ElpxArchive` inspects the ZIP central directory and rejects the whole
package on the first problem:

- entry names that are absolute, contain `..`, backslashes, drive letters or URL schemes, control
  characters or excessive length;
- reserved characters (`<`, `>`, `:`, `"`, `|`, `?`, `*`) on new uploads. A save accepts them only in
  names that the current revision already has, and names the others in the error. Existing revisions
  retain the previous filename rules when read or rebuilt on a compatible filesystem. A legacy
  encoded question mark is recovered only from the same signed path before normal validation;
- duplicates, including case-insensitive ones;
- entry names with more than 20 folders;
- server configuration or server-executable files (`.htaccess`, `web.config`, `.php*`, `.jsp*`,
  `.asp*`, `.cgi`, `.pl`, `.py`, ...), following the WordPress and Omeka S integrations;
- more files, more decompressed bytes or a higher compression ratio than configured; extraction
  counts the bytes actually inflated, so forged size headers cannot bypass the limits;
- missing `content.xml`, legacy `contentv3.xml` projects and non-ZIP files.

`content.xml` is read with a streaming StAX parser with DTDs and external entities disabled. Only
its first 8 MiB are read, up to the page tree, with at most 5,000 names.
Extraction writes regular files only (never symlinks) into a private staging directory outside the
web application, verifies the result and moves it into place atomically. Handled failures discard
the staging directory. A process killed during extraction can leave an incomplete staging directory.

### Content isolation (browser)

- Widget and manager previews use `sandbox="allow-scripts allow-forms allow-downloads"`.
  HTML responses repeat the sandbox in CSP, including when opened directly. Author and theme
  scripts run automatically with an opaque origin. They cannot read the portal DOM, cookies or
  storage. The shared player provides local activity storage in memory for the current document.
- Both frames delegate full screen to any origin (`allow="fullscreen *"`). An opaque document
  matches no named origin, so Firefox and Safari refuse an activity's own full-screen button
  otherwise. Autoplay, encrypted media and picture-in-picture stay limited to the frame's source.
- `connect-src` covers only the signed revision directory. The servlet uses `nosniff`,
  `no-referrer` and `private, no-store, no-transform`. The response policy disallows plugins,
  base URL changes and form submissions. Non-HTML assets have their own scriptless sandbox.
  The viewer blocks direct access to `content.xml`. The package's own download button gets a short
  script that opens the token URL of the original archive, so it never rebuilds an incomplete copy.
- Only HTML resources under `content/resources/` can be framed by an opaque parent. The servlet
  clears the portal's default `X-Frame-Options` value for those responses. The signed
  URL and response sandbox still apply. Anyone holding that URL can embed the resource.
  Course pages and other files keep `frame-ancestors 'self'`.
- Isolation does not prevent outbound communication. Scripts can disclose data using permitted
  network resources, including HTTPS images and media. Avoid entering sensitive information.
  Supported external frames use a play button. The trusted host creates the provider player on
  request in the original slot, outside the opaque document.
- Liferay checks permissions before issuing a signed URL. Its HMAC covers the virtual instance,
  resource, version and expiry. Treat the URL as a bearer credential for that revision, including
  its original downloadable archive, even when the widget hides the download button. Do not log
  or share it. A logout or permission change does not immediately revoke an issued URL.
  `contentURLLifetimeMinutes` defaults to 480 minutes, rounded up to the next hour.

### Authentication, authorization and CSRF

- The REST API requires an authenticated user. Browser sessions must send Liferay's CSRF token
  (`x-csrf-token` or `p_auth`); Basic authentication is accepted for automation. Guests get
  published content only through signed content URLs.
- Every operation goes through the permission-checking Documents and Media services: VIEW to read,
  UPDATE to edit, publish, unpublish or preview other versions, DELETE to delete, PERMISSIONS to
  manage permissions. Adding resources also requires the eXeLearning application's
  *Access in Site Administration* permission because Documents and Media lets every site member add
  documents by default.
- Resources a user cannot view are reported as not found, so identifiers cannot be probed. Site and
  virtual instance boundaries are checked on every call.
- Saves send the edited version in `If-Match`; stale editors get `409 Conflict`, and a cluster-wide
  lock prevents concurrent saves of the same resource.

### Teacher mode is not access control

The widget can append `?exe-teacher=1` for users who can edit the resource, which only shows
eXeLearning's teacher-mode toggle. Teacher-only content is still delivered to every viewer of the
package; never put confidential answers in it.

### The embedded editor

The editor is trusted, version-pinned code bundled in the release. Preview documents run inside
the editor's own isolated viewer, including in its detached tab. The editor itself uses the portal
origin for IndexedDB and its service worker. It processes edited markup using eXeLearning's
sanitizer. Update permission is required to save changes. For stricter isolation, serve the
editor from a separate host and list the portal origin in *Allowed Editor Parent Origins* (see
[docs/configuration.md](docs/configuration.md)).

### Deployment

- No credentials are hard-coded; the development stack reads them from `.env`, which is ignored by
  Git. The demo users and the `LPS-178052` feature flag exist only in the development stack.
- Release archives are checked for development files, carry SHA-256 checksums and build provenance
  attestations.
