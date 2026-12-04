import { Injectable } from '@angular/core';

/** What another app shared with Desconfia. */
export interface Shared {
  title: string;
  text: string;
  url: string;
  files: File[];
}

/** As public/sw.js keeps it in Cache Storage. */
interface KeptShare {
  title: string;
  text: string;
  url: string;
  files: { key: string; name: string; type: string }[];
  at: number;
}

export const SHARE_CACHE = 'desconfia-compartilhado';
export const MESSAGE_KEY = '/compartilhar/mensagem';
// a share left behind (signed out, closed too soon) is not mistaken for a new one
const MAX_AGE_MS = 10 * 60 * 1000;

/** The prints and PDFs shared from other apps, kept by the service worker until the share page sends them (RF04). */
@Injectable({ providedIn: 'root' })
export class SharedInbox {
  /** Takes what was shared and deletes it from the phone; null when nothing recent is waiting. */
  async take(): Promise<Shared | null> {
    if (typeof caches === 'undefined') {
      return null;
    }
    try {
      const cache = await caches.open(SHARE_CACHE);
      const message = await cache.match(MESSAGE_KEY);
      if (!message) {
        return null;
      }
      const kept = (await message.json()) as KeptShare;
      if (Date.now() - kept.at > MAX_AGE_MS) {
        return null;
      }
      const files = await Promise.all(
        kept.files.map(async ({ key, name, type }) => {
          const body = await cache.match(key);
          return body ? new File([await body.blob()], name, { type }) : null;
        }),
      );
      return {
        title: kept.title,
        text: kept.text,
        url: kept.url,
        files: files.filter((file): file is File => file !== null),
      };
    } finally {
      await caches.delete(SHARE_CACHE);
    }
  }
}
