/**
 * SPDX-FileCopyrightText: (c) 2026 eXeLearning contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package org.exelearning.liferay.content;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.repository.model.FileVersion;
import com.liferay.portal.kernel.util.HttpComponentsUtil;
import com.liferay.portal.kernel.util.Portal;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;

import java.net.URI;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.servlet.Servlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.exelearning.liferay.elpx.ElpxArchive;
import org.exelearning.liferay.resource.ExeResourceService;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Serves published HTML5 exports at
 * <code>/o/exelearning-content/{token}/{path}</code>. The signed token is the
 * only credential, so relative links keep working inside the sandboxed iframe
 * without relying on portal cookies. The response CSP also enforces an
 * opaque origin for documents opened directly.
 *
 * @author eXeLearning contributors
 */
@Component(
	property = {
		"osgi.http.whiteboard.context.path=/",
		"osgi.http.whiteboard.servlet.name=org.exelearning.liferay.content.ContentServlet",
		"osgi.http.whiteboard.servlet.pattern=" + ExeResourceService.CONTENT_SERVLET_PATH + "/*"
	},
	service = Servlet.class
)
public class ContentServlet extends HttpServlet {

	/**
	 * Features the package frames delegate to the course. An opaque document
	 * matches no named origin, so only <code>fullscreen *</code> lets an
	 * activity's own full-screen button work in Firefox and WebKit. The other
	 * features stay limited to the frame's source.
	 */
	public static final String ALLOW =
		"fullscreen *; autoplay; encrypted-media; picture-in-picture";

	/**
	 * Sandbox tokens shared by the iframe attribute and the response CSP. They
	 * match eXeLearning's public viewer policy and deliberately omit
	 * <code>allow-same-origin</code>.
	 */
	public static final String SANDBOX =
		"allow-scripts allow-forms allow-downloads";

	public static final String CONTENT_SECURITY_POLICY = String.join(
		"; ", "sandbox " + SANDBOX, "default-src 'self'",
		"img-src 'self' data: blob: https:",
		"media-src 'self' data: blob: https:", "font-src 'self' data: https:",
		"style-src 'self' 'unsafe-inline' https:",
		"script-src 'self' 'unsafe-inline' 'unsafe-eval' " +
			"https://www.youtube.com https://s.ytimg.com " +
				"https://cdn.jsdelivr.net https://player.vimeo.com",
		"worker-src 'self' blob:", "frame-src 'self'", "object-src 'none'",
		"base-uri 'none'", "form-action 'none'");

	@Override
	protected void doGet(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws IOException {

		String pathInfo = httpServletRequest.getPathInfo();

		if ((pathInfo == null) || (pathInfo.length() < 2)) {
			FileResponses.error(
				httpServletResponse, HttpServletResponse.SC_NOT_FOUND);

			return;
		}

		int index = pathInfo.indexOf('/', 1);

		String token =
			(index < 0) ? pathInfo.substring(1) : pathInfo.substring(1, index);

		try {
			long companyId = _portal.getCompanyId(httpServletRequest);

			ContentToken contentToken = ContentToken.verify(
				_exeResourceService.getTokenKey(companyId), companyId, token,
				System.currentTimeMillis() / 1000);

			if (contentToken == null) {
				FileResponses.error(
					httpServletResponse, HttpServletResponse.SC_FORBIDDEN);

				return;
			}

			httpServletResponse.setHeader("Referrer-Policy", "no-referrer");

			if (index < 0) {
				_sendPackage(
					httpServletRequest, httpServletResponse, companyId,
					contentToken);

				return;
			}

			String revision =
				_portal.getPathModule() +
					ExeResourceService.CONTENT_SERVLET_PATH + "/" + token + "/";

			String relativePath = pathInfo.substring(index + 1);

			// Liferay truncates pathInfo at a decoded question mark. Read
			// legacy filenames from the original path of this revision.

			String requestURI = _portal.getOriginalServletRequest(
				httpServletRequest
			).getRequestURI();

			if ((requestURI.contains("%3F") || requestURI.contains("%3f")) &&
				requestURI.startsWith(revision)) {

				String path = requestURI.substring(revision.length());

				relativePath = HttpComponentsUtil.decodePath(
					path.replace("+", "%2B"));
			}

			if (relativePath.isEmpty() || relativePath.endsWith("/")) {
				relativePath += ElpxArchive.INDEX_HTML;
			}

			Path file = _exeResourceService.getPublicationStore(
			).resolve(
				_exeResourceService.getPublication(
					companyId, contentToken.getFileEntryId(),
					contentToken.getVersion()),
				relativePath
			);

			if ((file == null) || file.endsWith(ElpxArchive.CONTENT_XML)) {
				FileResponses.error(
					httpServletResponse, HttpServletResponse.SC_NOT_FOUND);

				return;
			}

			String name = file.getFileName(
			).toString();

			boolean html = ContentTypes.get(
				name
			).startsWith(
				"text/html"
			);

			boolean nested = false;

			if (html && relativePath.startsWith("content/resources/")) {
				nested = true;
			}

			httpServletResponse.setHeader("Access-Control-Allow-Origin", "*");
			httpServletResponse.setHeader(
				"Cache-Control", "private, no-store, no-transform");
			httpServletResponse.setHeader(
				"Content-Security-Policy",
				html ? _documentPolicy(httpServletRequest, revision, nested) :
					"sandbox; default-src 'none'; frame-ancestors 'self'");
			httpServletResponse.setHeader(
				"Cross-Origin-Resource-Policy", "cross-origin");
			httpServletResponse.setHeader(
				"Permissions-Policy",
				"camera=(), microphone=(), geolocation=(), payment=()");

			if (nested) {

				// Tomcat ignores a null value and would keep the portal's
				// SAMEORIGIN, which cannot match an opaque parent.

				httpServletResponse.setHeader("X-Frame-Options", "");
			}

			if (relativePath.equals(_DOWNLOAD_SCRIPT)) {
				byte[] script = _getDownloadScript(revision);

				FileResponses.send(
					httpServletRequest, httpServletResponse, name,
					script.length, new ByteArrayInputStream(script));

				return;
			}

			try (InputStream inputStream = Files.newInputStream(file)) {
				long length = Files.size(file);

				if (html) {
					byte[] prefix = inputStream.readNBytes(8192);

					byte[] page = _withPlayer(prefix);

					FileResponses.send(
						httpServletRequest, httpServletResponse, name,
						(length - prefix.length) + page.length,
						new SequenceInputStream(
							new ByteArrayInputStream(page), inputStream));
				}
				else {
					FileResponses.send(
						httpServletRequest, httpServletResponse, name, length,
						inputStream);
				}
			}
		}
		catch (PortalException portalException) {
			if (_log.isDebugEnabled()) {
				_log.debug(portalException);
			}

			FileResponses.error(
				httpServletResponse, HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// WebKit needs an explicit source for fetch from an opaque origin.
	// Limit it to this signed revision, including the trailing slash.

	private String _documentPolicy(
		HttpServletRequest httpServletRequest, String revision,
		boolean nested) {

		URI portal = URI.create(_portal.getPortalURL(httpServletRequest));

		return CONTENT_SECURITY_POLICY +
			(nested ? "" : "; frame-ancestors 'self'") + "; connect-src " +
				portal.resolve(revision);
	}

	/**
	 * Replaces eXeLearning's script, which rebuilds the package from the
	 * published files. Without <code>content.xml</code> the result could not be
	 * edited again, so the button downloads the original package instead.
	 */
	private byte[] _getDownloadScript(String revision) {
		String url = revision.substring(0, revision.length() - 1);

		String script =
			"window.downloadElpx = () => location.assign('" + url + "');";

		return script.getBytes(StandardCharsets.UTF_8);
	}

	/**
	 * Sends the original package of the revision a token grants access to,
	 * which backs the widget's download button for every viewer, guests
	 * included.
	 */
	private void _sendPackage(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse, long companyId,
			ContentToken contentToken)
		throws IOException, PortalException {

		FileVersion fileVersion = _exeResourceService.getFileVersion(
			companyId, contentToken.getFileEntryId(),
			contentToken.getVersion());

		httpServletResponse.setHeader("Cache-Control", "private, no-store");
		httpServletResponse.setHeader(
			"Content-Disposition",
			ContentDispositions.attachment(fileVersion.getFileName()));

		try (InputStream inputStream = fileVersion.getContentStream(true)) {
			FileResponses.send(
				httpServletRequest, httpServletResponse, "package.zip",
				fileVersion.getSize(), inputStream);
		}
	}

	// Only inspect the HTML prologue. A one-byte mapping preserves UTF-8 even
	// when the prefix ends in the middle of a character.

	private byte[] _withPlayer(byte[] prefix) {
		String html = new String(prefix, StandardCharsets.ISO_8859_1);

		Matcher matcher = _headPattern.matcher(html);

		int offset = matcher.find() ? matcher.end() : 0;

		String script =
			"<script src=\"" + _portal.getPathModule() +
				"/exelearning-web/js/exe-external-media-child.min.js" +
					"\"></script>";

		String page =
			html.substring(0, offset) + script + html.substring(offset);

		return page.getBytes(StandardCharsets.ISO_8859_1);
	}

	private static final String _DOWNLOAD_SCRIPT =
		"libs/exe_elpx_download/exe_elpx_download.js";

	private static final Pattern _headPattern = Pattern.compile(
		"^(?:\\u00EF\\u00BB\\u00BF)?\\s*(?:<!doctype\\b[^>]*>\\s*)?" +
			"(?:<html\\b[^>]*>\\s*)?(?:<head\\b[^>]*>)?",
		Pattern.CASE_INSENSITIVE);
	private static final Log _log = LogFactoryUtil.getLog(ContentServlet.class);

	private static final long serialVersionUID = 1L;

	@Reference
	private ExeResourceService _exeResourceService;

	@Reference
	private Portal _portal;

}