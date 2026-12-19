import { ExeLearningEditor } from './editor-element';
import { ExeLearningViewer } from './viewer';

declare global {
    interface Window {
        exeExternalMediaHost?: { observe(selector: string): void };
    }
}

/** Registers the custom elements once, even if the script is loaded again by SPA navigation. */
export function define(registry: CustomElementRegistry = customElements): void {
    // The shared observer also handles frames added and removed by SPA navigation.
    window.exeExternalMediaHost?.observe('iframe.exe-viewer-frame, iframe.exe-preview-frame');
    if (!registry.get('exelearning-editor')) {
        registry.define('exelearning-editor', ExeLearningEditor);
    }
    if (!registry.get('exelearning-viewer')) {
        registry.define('exelearning-viewer', ExeLearningViewer);
    }
}

define();
