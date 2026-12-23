// Turns the site into an app you can install and open with no internet.
// The real work is in public/sw.js (the service worker). This file only switches it on.
// Only on the built site (npm run build / the live site): while coding (npm run dev) a saved
// copy of the files would get in the way.
// It starts by itself when main.jsx imports this file.
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  window.addEventListener('load', async () => {
    try {
      // BASE_URL is "/" on a PC and "/JeevSetu-FullStack/" on GitHub Pages
      await navigator.serviceWorker.register(import.meta.env.BASE_URL + 'sw.js');
      const reg = await navigator.serviceWorker.ready;
      // Tell the worker which files this page already loaded, so they are saved for offline use.
      // Twice: now, and a little later when the other pages have been preloaded in the background.
      const tell = () => {
        const urls = performance.getEntriesByType('resource')
          .map((r) => r.name)
          .filter((name) => name.startsWith(location.origin) && name.includes('/assets/'));
        if (urls.length && reg.active) reg.active.postMessage({ type: 'save-files', urls });
      };
      tell();
      setTimeout(tell, 8000);
    } catch {
      // no service worker (private window, old browser): the site still works online as before
    }
  });
}
