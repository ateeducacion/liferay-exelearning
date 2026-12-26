import { expect, test } from '@playwright/test';
import { ADMIN, fixture, login, publish, uniqueName, uploadOk } from '../support/liferay';
import { CONTENT_XML, zip } from '../support/zip';
import { adminContext, content, openResource, pageFor, resourceAction, status } from './helpers';

test('E2E-03 a published resource renders with navigation, assets and interactive activities', async ({ page }) => {
    const { admin, groupId } = await adminContext();
    const resource = await uploadOk(admin, groupId, fixture('valid/multipage-interactive.elpx'), uniqueName('e2e-pub'));

    await login(page, ADMIN);
    await openResource(page, resource.title);
    await resourceAction(page, 'Publish');
    await expect(page.locator('.alert-success')).toBeVisible();
    await expect(status(page)).toHaveText('Published');

    const path = await pageFor(admin, groupId, 'e2e-publication', resource.id);
    await page.context().clearCookies();
    await page.goto(path);

    const frame = content(page);
    await expect(frame.locator('h1, .page-title').first()).toBeVisible();
    const images = await frame
        .locator('img')
        .evaluateAll(
            nodes => nodes.filter(n => n instanceof HTMLImageElement && n.complete && n.naturalWidth > 0).length,
        );
    expect(images).toBeGreaterThan(0);

    const links = frame.locator('#siteNav a').filter({ visible: true });
    expect(await links.count()).toBeGreaterThan(3);
    const viewer = page.frame({ url: /\/o\/exelearning-content\// });
    await links.nth(2).click();
    await expect.poll(() => viewer?.url()).toMatch(/\/html\/.+\.html(?:[?#]|$)/);

    // Interactive activity: the true/false iDevice evaluates the learner's answer.
    const quiz = await uploadOk(admin, groupId, fixture('valid/true-or-false.elpx'), uniqueName('e2e-quiz'));
    await admin.post(`/o/exelearning/v1/resources/${quiz.id}/publish`);
    await page.goto(await pageFor(admin, groupId, 'e2e-quiz', quiz.id));
    const game = content(page).locator('.exe-trueorfalse-container').first();
    await expect(game).toBeVisible();
    const answers = game.locator('input[type=radio]');
    await expect(answers.first()).toBeVisible();
    await answers.first().check();
    await game.getByRole('button', { name: /Comprobar|Check/ }).click();
    await expect(game).toContainText(/Puntuación|Score|correct|Correcto|superada/i);
    await admin.dispose();
});

test('the manager and guest widget play external video in its original slot on request', async ({ page }) => {
    const { admin, groupId } = await adminContext();
    const name = uniqueName('e2e-inline');
    const data = zip([
        { name: 'content.xml', data: CONTENT_XML.replace('Adversarial fixture', name) },
        {
            name: 'index.html',
            data: `<!doctype html><html><head><title>Video</title></head><body>
                <p id="status">Waiting</p>
                <script>document.getElementById('status').textContent = self.origin;</script>
                <iframe width="420" height="236" title="Video" src="https://www.youtube.com/embed/aqz-KE-bpKQ"></iframe>
            </body></html>`,
        },
    ]);
    const resource = await uploadOk(admin, groupId, data, name);
    await publish(admin, resource.id, resource.version);
    const path = await pageFor(admin, groupId, 'e2e-inline', resource.id);
    await admin.dispose();

    // Exercise the real player bridge without contacting a video provider in CI.
    await page.route(/^https:\/\/www\.youtube(-nocookie)?\.com\//, route => route.abort());
    await login(page, ADMIN);
    await openResource(page, resource.title);
    for (const selector of ['iframe.exe-preview-frame', 'iframe.exe-viewer-frame']) {
        if (selector === 'iframe.exe-viewer-frame') {
            await page.context().clearCookies();
            await page.goto(path);
        }
        const course = page.frameLocator(selector);
        await expect(course.locator('#status')).toHaveText('null');
        // The opaque course matches no origin, so its own full-screen buttons need the wildcard.
        await expect(page.locator(selector)).toHaveAttribute('allow', /^fullscreen \*;/);
        const slot = course.locator('[data-exe-embed-facade]');
        await expect(slot).toBeVisible();
        const player = page.locator('iframe[src*="youtube-nocookie.com/embed/aqz-KE-bpKQ"]');
        await expect(player).toHaveCount(0);
        await slot.getByRole('button').first().click();
        await expect(player).toBeVisible();
        await expect
            .poll(async () => {
                const box = await player.boundingBox();
                const target = await slot.boundingBox();
                if (!box || !target) return false;
                return (['x', 'y', 'width', 'height'] as const).every(k => Math.abs(box[k] - target[k]) < 3);
            })
            .toBe(true);
    }
});
