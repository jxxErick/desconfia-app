import { MESSAGE_KEY, SHARE_CACHE, SharedInbox } from './shared-inbox';

/** Cache Storage as public/sw.js leaves it: a message and the files it lists. */
function storage(entries: Record<string, { json?: unknown; blob?: Blob }>) {
  const deleted: string[] = [];
  const cache = {
    match: async (key: string) => {
      const entry = entries[key];
      return entry
        ? { json: async () => entry.json, blob: async () => entry.blob ?? new Blob() }
        : undefined;
    },
  };
  return {
    deleted,
    caches: {
      open: async () => cache,
      delete: async (name: string) => {
        deleted.push(name);
        return true;
      },
    },
  };
}

function kept(at: number, files: { key: string; name: string; type: string }[] = []) {
  return { title: '', text: 'Olha isso', url: 'https://golpe.example', files, at };
}

describe('SharedInbox', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('takes the shared message and files, then forgets them', async () => {
    const fake = storage({
      [MESSAGE_KEY]: {
        json: kept(Date.now(), [
          { key: '/compartilhar/arquivo/0', name: 'print.png', type: 'image/png' },
        ]),
      },
      '/compartilhar/arquivo/0': { blob: new Blob(['png bytes']) },
    });
    vi.stubGlobal('caches', fake.caches);

    const shared = await new SharedInbox().take();

    expect(shared?.text).toBe('Olha isso');
    expect(shared?.url).toBe('https://golpe.example');
    expect(shared?.files.map((file) => [file.name, file.type, file.size])).toEqual([
      ['print.png', 'image/png', 9],
    ]);
    expect(fake.deleted).toEqual([SHARE_CACHE]);
  });

  it('drops a share left behind long ago', async () => {
    const fake = storage({ [MESSAGE_KEY]: { json: kept(Date.now() - 11 * 60 * 1000) } });
    vi.stubGlobal('caches', fake.caches);

    expect(await new SharedInbox().take()).toBeNull();
    expect(fake.deleted).toEqual([SHARE_CACHE]);
  });

  it('has nothing when nothing was shared or the browser has no Cache Storage', async () => {
    vi.stubGlobal('caches', storage({}).caches);
    expect(await new SharedInbox().take()).toBeNull();

    vi.stubGlobal('caches', undefined);
    expect(await new SharedInbox().take()).toBeNull();
  });
});
