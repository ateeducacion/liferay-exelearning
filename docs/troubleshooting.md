# Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| `make up` times out waiting for the portal | First boot can take several minutes. Check `make logs`; give Docker at least 6 GB of memory; lower `LIFERAY_JVM_OPTS` if the host is short of memory. |
| `Unable to write <jar>` in the log | A JAR copied into `deploy` is not writable by the `liferay` user. Use `make deploy`, which streams it as that user. |
| `make health` fails on *REST API* or *editor* | The bundles are not active. Run `make deploy` (`FORCE=1` to recopy) and look for `STARTED org.exelearning.liferay.*`. |
| *Edit with eXeLearning* is missing | Check Update permission, `editorEnabled` and that both JARs are from the same compatible package. Editors without `app/preview.html` or the player files are unavailable. |
| A build reports a missing preview shell or a media hash mismatch | Use the [review build](development.md#isolated-preview-review-build) for this draft. Check the upstream version and rebuild a stale cache with `EXELEARNING_EDITOR_FORCE=1`. |
| Large uploads fail at 100 MiB | Check the [portal, document and proxy limits](configuration.md#large-packages), including for REST uploads. |
| *The package has no HTML export* | The `.elpx` only contains `content.xml`. Open it with *Edit with eXeLearning* and save it to generate the export. |
| *Legacy eXeLearning project* | `.elp` projects from eXeLearning 2/3 are not supported. Open and save them with eXeLearning 4. |
| Widget says the resource is not available | It is not published, belongs to another site, or the user lacks *View* permission. |
| Published content stops working after a long time on one page | Content URLs expire after `contentURLLifetimeMinutes`; reloading the page issues new ones. |
| Site members cannot add resources | Adding needs the *eXeLearning* application permission plus Documents and Media *Add Document* (see installation). |
| Browser console: `Cannot read properties of null (reading 'addEventListener')` on admin lists with more than 20 items | Liferay 7.4 GA132 paginator bug; the native Bookmarks application shows the same error. Pagination still works. |
| Console: `Failed to initialize Teacher Mode` inside published content | Printed by eXeLearning's export script when it runs in the sandboxed (opaque) origin; harmless. |
| `make seed` fails creating pages | The development stack needs feature flag `LPS-178052`, set in `docker-compose.yml`; recreate the container with `make upd`. |
