/*
 * Desconfia's service worker: the Angular one (app updates and the offline shell) plus the share sheet with files
 * (RF04). Android sends shared prints and PDFs by POST; they wait here, in Cache Storage, until the share page sends
 * them to the API with its CSRF token and deletes them. Nothing else is kept.
 */
const SHARE_PATH = '/compartilhar';
const SHARE_CACHE = 'desconfia-compartilhado';

// registered before the Angular worker, which would send the POST on to the network
self.addEventListener('fetch', (event) => {
  const { pathname } = new URL(event.request.url);
  if (event.request.method === 'POST' && pathname === SHARE_PATH) {
    event.stopImmediatePropagation();
    event.respondWith(keepShared(event.request));
  }
});

async function keepShared(request) {
  try {
    const form = await request.formData();
    await caches.delete(SHARE_CACHE);
    const cache = await caches.open(SHARE_CACHE);
    const files = form.getAll('files').filter((file) => typeof file !== 'string' && file.size > 0);
    const kept = await Promise.all(
      files.map(async (file, index) => {
        const key = `${SHARE_PATH}/arquivo/${index}`;
        await cache.put(key, new Response(file));
        return { key, name: file.name, type: file.type };
      }),
    );
    const shared = {
      title: field(form, 'title'),
      text: field(form, 'text'),
      url: field(form, 'url'),
      files: kept,
      at: Date.now(),
    };
    await cache.put(
      `${SHARE_PATH}/mensagem`,
      new Response(JSON.stringify(shared), { headers: { 'Content-Type': 'application/json' } }),
    );
    return Response.redirect(`${SHARE_PATH}?recebido=1`, 303);
  } catch {
    return Response.redirect(`${SHARE_PATH}?falhou=1`, 303);
  }
}

function field(form, name) {
  const value = form.get(name);
  return typeof value === 'string' ? value : '';
}

importScripts('./ngsw-worker.js');
