/**
 * SPDX-FileCopyrightText: (c) 2026 eXeLearning contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package org.exelearning.liferay.content;

import com.liferay.document.library.kernel.exception.NoSuchFileEntryException;
import com.liferay.portal.kernel.repository.model.FileVersion;
import com.liferay.portal.kernel.util.Portal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Arrays;

import javax.servlet.http.HttpServletRequest;

import org.exelearning.liferay.publication.PublicationStore;
import org.exelearning.liferay.resource.ExeResourceService;
import org.exelearning.liferay.test.LiferayMocks;
import org.exelearning.liferay.test.ServletMocks;
import org.exelearning.liferay.test.TestZips;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import org.mockito.Mockito;

/**
 * @author eXeLearning contributors
 */
public class ContentServletTest {

	@Before
	public void setUp() throws Exception {
		Path root = temporaryFolder.newFolder(
		).toPath();

		_publicationStore = new PublicationStore(root.resolve("store"));

		_package = TestZips.write(root.resolve("p.elpx"), TestZips.package_());

		_publication = _publicationStore.publish(
			_COMPANY_ID, _FILE_ENTRY_ID, "1.0", _package,
			TestZips.configuration());

		Mockito.when(
			_exeResourceService.getTokenKey(_COMPANY_ID)
		).thenReturn(
			_KEY
		);

		Mockito.when(
			_exeResourceService.getPublication(
				_COMPANY_ID, _FILE_ENTRY_ID, "1.0")
		).thenReturn(
			_publication
		);

		Mockito.when(
			_exeResourceService.getPublicationStore()
		).thenReturn(
			_publicationStore
		);

		Mockito.when(
			_portal.getCompanyId(Mockito.any(HttpServletRequest.class))
		).thenReturn(
			_COMPANY_ID
		);

		Mockito.when(
			_portal.getOriginalServletRequest(
				Mockito.any(HttpServletRequest.class))
		).thenReturn(
			_originalRequest
		);

		Mockito.when(
			_originalRequest.getRequestURI()
		).thenReturn(
			"/o/exelearning-content/"
		);

		Mockito.when(
			_portal.getPortalURL(Mockito.any(HttpServletRequest.class))
		).thenReturn(
			"https://portal.example"
		);

		Mockito.when(
			_portal.getPathModule()
		).thenReturn(
			"/o"
		);

		TestZips.setField(
			_contentServlet, "_exeResourceService", _exeResourceService);
		TestZips.setField(_contentServlet, "_portal", _portal);
	}

	@Test
	public void testCourseFramesDelegateFullScreenToOpaqueDocuments() {
		Assert.assertEquals(
			"fullscreen *; autoplay; encrypted-media; picture-in-picture",
			ContentServlet.ALLOW);
	}

	@Test
	public void testDownloadsThePackageOfTheTokenRevision() throws Exception {
		FileVersion fileVersion = LiferayMocks.fileVersion("1.0", _package);

		Mockito.when(
			_exeResourceService.getFileVersion(
				_COMPANY_ID, _FILE_ENTRY_ID, "1.0")
		).thenReturn(
			fileVersion
		);

		ServletMocks.Recorder recorder = _get("/" + _token());

		Assert.assertEquals(200, recorder.status);
		Assert.assertEquals("application/zip", recorder.contentType);
		Assert.assertArrayEquals(
			Files.readAllBytes(_package), recorder.body.toByteArray());
		Assert.assertTrue(
			recorder.headers.get(
				"Content-Disposition"
			).startsWith(
				"attachment; filename=\"demo.elpx\""
			));
	}

	@Test
	public void testPackageButtonDownloadsTheOriginalPackage()
		throws Exception {

		Path script = _publication.resolve(
			"libs/exe_elpx_download/exe_elpx_download.js");

		Files.createDirectories(script.getParent());
		Files.writeString(script, "rebuild();");

		String token = _token();

		ServletMocks.Recorder recorder = _get(
			"/" + token + "/libs/exe_elpx_download/exe_elpx_download.js");

		String body = recorder.bodyText();

		Assert.assertEquals(200, recorder.status);
		Assert.assertEquals(
			"text/javascript; charset=utf-8", recorder.contentType);

		Assert.assertFalse(body.contains("rebuild"));
		Assert.assertTrue(body.contains("window.downloadElpx"));
		Assert.assertTrue(
			body.contains("'/o/exelearning-content/" + token + "'"));
		Assert.assertEquals(
			body.getBytes(StandardCharsets.UTF_8).length,
			recorder.contentLength);
	}

	@Test
	public void testReadsStoredNamesTruncatedByPortalDispatch()
		throws Exception {

		String token = _token();

		String prefix = "/o/exelearning-content/" + token + "/";

		Mockito.when(
			_originalRequest.getRequestURI()
		).thenReturn(
			prefix + "media/a+b%3F.txt", prefix + "media/a+b%3f.txt",
			"/unrelated/media/a+b%3F.txt"
		);

		PublicationStore store = Mockito.mock(PublicationStore.class);

		Mockito.when(
			_exeResourceService.getPublicationStore()
		).thenReturn(
			store
		);

		Mockito.when(
			store.resolve(_publication, "media/a+b?.txt")
		).thenReturn(
			_publication.resolve("index.html")
		);

		String path = "/" + token + "/media/a+b";

		Assert.assertEquals(200, _get(path).status);
		Assert.assertEquals(200, _get(path).status);
		Assert.assertEquals(404, _get(path).status);
	}

	@Test
	public void testRejectsMissingForgedAndExpiredTokens() throws Exception {
		Assert.assertEquals(404, _get(null).status);
		Assert.assertEquals(404, _get("/").status);
		Assert.assertEquals(403, _get("/garbage/index.html").status);

		String expired = ContentToken.issue(
			_KEY, _COMPANY_ID, _FILE_ENTRY_ID, "1.0", 1);

		Assert.assertEquals(403, _get("/" + expired + "/index.html").status);

		String foreign = ContentToken.issue(
			_KEY, 99, _FILE_ENTRY_ID, "1.0", Long.MAX_VALUE / 2000);

		Assert.assertEquals(403, _get("/" + foreign + "/index.html").status);
	}

	@Test
	public void testReportsMissingFilesAndRevisions() throws Exception {
		Assert.assertEquals(404, _get("/" + _token() + "/missing.html").status);
		Assert.assertEquals(404, _get("/" + _token() + "/content.xml").status);
		Assert.assertEquals(404, _get("/" + _token() + "/../../p.elpx").status);

		Mockito.when(
			_exeResourceService.getPublication(
				_COMPANY_ID, _FILE_ENTRY_ID, "1.0")
		).thenThrow(
			new NoSuchFileEntryException()
		);

		Assert.assertEquals(404, _get("/" + _token() + "/index.html").status);
	}

	@Test
	public void testServesEmbeddedHtmlWithOpaqueParent() throws Exception {
		Path nested = _publication.resolve("content/resources/demo/index.html");

		Files.createDirectories(nested.getParent());
		Files.writeString(nested, "<html>Nested</html>");

		ServletMocks.Recorder recorder = _get(
			"/" + _token() + "/content/resources/demo/index.html");

		Assert.assertEquals(200, recorder.status);

		String policy = recorder.headers.get("Content-Security-Policy");

		Assert.assertTrue(
			policy.startsWith("sandbox " + ContentServlet.SANDBOX));
		Assert.assertFalse(policy.contains("frame-ancestors"));

		Assert.assertEquals("", recorder.headers.get("X-Frame-Options"));
	}

	@Test
	public void testServesSandboxedContent() throws Exception {
		String token = _token();

		ServletMocks.Recorder recorder = _get("/" + token + "/");

		Assert.assertEquals(200, recorder.status);
		Assert.assertEquals(
			"<html>" + _SCRIPT + "<body>Home</body></html>",
			recorder.bodyText());
		Assert.assertEquals("text/html; charset=utf-8", recorder.contentType);

		String contentSecurityPolicy = recorder.headers.get(
			"Content-Security-Policy");

		Assert.assertTrue(
			contentSecurityPolicy.startsWith(
				"sandbox " + ContentServlet.SANDBOX + ";"));
		Assert.assertFalse(contentSecurityPolicy.contains("allow-same-origin"));
		Assert.assertFalse(contentSecurityPolicy.contains("allow-popups"));
		Assert.assertTrue(contentSecurityPolicy.contains("frame-src 'self';"));
		Assert.assertTrue(contentSecurityPolicy.contains("form-action 'none'"));
		Assert.assertTrue(
			contentSecurityPolicy.endsWith(
				"connect-src https://portal.example/o/exelearning-content/" +
					token + "/"));

		Assert.assertTrue(
			contentSecurityPolicy.contains("frame-ancestors 'self'"));

		Assert.assertEquals(
			"nosniff", recorder.headers.get("X-Content-Type-Options"));
		Assert.assertEquals(
			"no-referrer", recorder.headers.get("Referrer-Policy"));
		Assert.assertEquals(
			"private, no-store, no-transform",
			recorder.headers.get("Cache-Control"));

		recorder = _get("/" + _token() + "/html/page-2.html");

		Assert.assertEquals(
			"<html>" + _SCRIPT + "<body>Page 2</body></html>",
			recorder.bodyText());
	}

	@Test
	public void testInjectsBeforeAuthorScriptsAndPreservesBytes()
		throws Exception {

		String head =
			"\uFEFF<!DOCTYPE html>\n<HTML lang=\"es\"><HEAD id=\"main\">";
		String body =
			"<script>document.title = 'vídeo'</script></HEAD>" +
				"é".repeat(9000);

		Files.writeString(_publication.resolve("entry.HTM"), head + body);

		String path = "/" + _token() + "/entry.HTM";

		String expected = head + _SCRIPT + body;

		byte[] bytes = expected.getBytes(StandardCharsets.UTF_8);

		ServletMocks.Recorder recorder = _get(path);

		Assert.assertEquals(expected, recorder.bodyText());
		Assert.assertEquals(bytes.length, recorder.contentLength);

		recorder = _request(path, "HEAD", null);

		Assert.assertEquals(bytes.length, recorder.contentLength);
		Assert.assertEquals("", recorder.bodyText());

		recorder = _request(path, "GET", "bytes=8180-8300");

		Assert.assertEquals(206, recorder.status);
		Assert.assertArrayEquals(
			Arrays.copyOfRange(bytes, 8180, 8301), recorder.body.toByteArray());

		Assert.assertEquals(
			head + body, Files.readString(_publication.resolve("entry.HTM")));
	}

	@Test
	public void testMediaBypassesHtmlInjection() throws Exception {
		Files.writeString(_publication.resolve("clip.mp4"), "123456789");

		ServletMocks.Recorder recorder = _request(
			"/" + _token() + "/clip.mp4", "GET", "bytes=-4");

		Assert.assertEquals(206, recorder.status);
		Assert.assertEquals("6789", recorder.bodyText());
		Assert.assertEquals("video/mp4", recorder.contentType);
		Assert.assertEquals(
			"sandbox; default-src 'none'; frame-ancestors 'self'",
			recorder.headers.get("Content-Security-Policy"));
		Assert.assertNull(recorder.headers.get("X-Frame-Options"));
	}

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	private ServletMocks.Recorder _get(String pathInfo) throws Exception {
		return _request(pathInfo, "GET", null);
	}

	private ServletMocks.Recorder _request(
			String pathInfo, String method, String range)
		throws Exception {

		HttpServletRequest httpServletRequest = Mockito.mock(
			HttpServletRequest.class);

		Mockito.when(
			httpServletRequest.getHeader("Range")
		).thenReturn(
			range
		);

		Mockito.when(
			httpServletRequest.getMethod()
		).thenReturn(
			method
		);

		Mockito.when(
			httpServletRequest.getPathInfo()
		).thenReturn(
			pathInfo
		);

		ServletMocks.Recorder recorder = ServletMocks.response();

		_contentServlet.doGet(httpServletRequest, recorder.httpServletResponse);

		return recorder;
	}

	private String _token() {
		return ContentToken.issue(
			_KEY, _COMPANY_ID, _FILE_ENTRY_ID, "1.0",
			(System.currentTimeMillis() / 1000) + 3600);
	}

	private static final String _SCRIPT =
		"<script src=\"/o/exelearning-web/js" +
			"/exe-external-media-child.min.js\"></script>";

	private static final long _COMPANY_ID = 10L;

	private static final long _FILE_ENTRY_ID = 20L;

	private static final byte[] _KEY = "key".getBytes(StandardCharsets.UTF_8);

	private final ContentServlet _contentServlet = new ContentServlet();
	private final ExeResourceService _exeResourceService = Mockito.mock(
		ExeResourceService.class);
	private final HttpServletRequest _originalRequest = Mockito.mock(
		HttpServletRequest.class);
	private Path _package;
	private final Portal _portal = Mockito.mock(Portal.class);
	private Path _publication;
	private PublicationStore _publicationStore;

}