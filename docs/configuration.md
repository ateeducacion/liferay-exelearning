# Configuration

*Control Panel* › *System Settings* › *eXeLearning* (configuration PID
`org.exelearning.liferay.configuration.ExeLearningConfiguration`, also settable with an
`osgi/configs/org.exelearning.liferay.configuration.ExeLearningConfiguration.config` file).

| Setting | Default | Description |
| --- | --- | --- |
| `maxUploadSize` | `268435456` (256 MB) | Maximum size of an uploaded or saved `.elpx`. Liferay also enforces its own limits. See [large packages](#large-packages). |
| `maxExtractedSize` | `1073741824` (1 GB) | Maximum total size of a package's files once extracted. |
| `maxEntries` | `10000` | Maximum number of files in a package. |
| `maxCompressionRatio` | `200` | Packages that expand to more than 10 MB and more than this many times their size are rejected. |
| `contentURLLifetimeMinutes` | `480` | Lifetime of signed content URLs (rounded up to the hour). Pages get fresh URLs on every load. |
| `editorEnabled` | `true` | Enables *Edit with eXeLearning* and `/o/exelearning-editor` when a compatible editor is installed. |
| `allowedEditorParentOrigins` | empty | Extra origins (`https://host:port`) allowed to frame the editor and exchange messages with it, for setups that serve the editor from another host. |

Example `.config` file:

```properties
contentURLLifetimeMinutes=I"240"
maxUploadSize=L"104857600"
editorEnabled=B"true"
```

## Saving in the editor

The Save button and Ctrl/Cmd+S use the same version check. A rejected
write keeps the draft open. If you accept the project style while the
editor is still loading, the dialog keeps the change and asks before
discarding it. Editors advertising `CONFIRM_SAVE` receive
the acknowledgement only after the new version is stored. If you edit
while saving, the dialog keeps its unsaved changes indicator. Publishing
remains a separate action.

## Widget preferences

Set per widget instance in its *Configuration*: resource, height (`600px` or `80vh`), show title,
allow full screen (shows or hides the widget's own button; an activity inside the course can still
go full screen with its own control), show download button, and *Teacher mode toggle for editors*
(adds eXeLearning's `?exe-teacher=1` for users who can edit the resource; presentation only, not
access control).

## Development stack (`.env`)

`LIFERAY_PORT`, `LIFERAY_ADMIN_PASSWORD`, `LIFERAY_JVM_OPTS`, `LIFERAY_DEBUG` (JPDA on
`127.0.0.1:8000`), `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `SEED_USER_PASSWORD`.
`docker-compose.yml` also enables, for development only, feature flag `LPS-178052` (headless page
creation used by `make seed`) and disables stranger e-mail verification for the demo users.

## Large packages

For a 200 MiB video, allow room for the rest of the ELPX and any form overhead. The default
portal request limit is 100 MiB and can affect REST uploads as well. If the site permits packages
up to 256 MiB, one example is a 272 MiB request limit (`285212672` bytes) under *System Settings*
› *Infrastructure* › *Upload Servlet Request*. Check *Documents and Media* › *File Size Limits*,
site and MIME restrictions, and any reverse proxy limit as well. See
[Liferay's file size guide](https://learn.liferay.com/w/dxp/digital-asset-management/uploading-and-managing/limiting-file-size).
The plugin leaves these settings unchanged.

Keep HTTP Range requests and `206 Partial Content` responses intact at the reverse proxy.
Configure the portal's public scheme, host, port and path correctly for the package's
`connect-src` policy.
