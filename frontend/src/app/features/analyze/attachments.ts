/** The same limits as the API (RF02), checked here first so nobody waits for an upload that will fail. */
export const MAX_FILES = 3;
export const MAX_FILE_BYTES = 10 * 1024 * 1024;
export const PICTURE_TYPES = 'image/jpeg,image/png,image/webp';
export const ACCEPTED_TYPES = `${PICTURE_TYPES},application/pdf`;

const TYPES = ACCEPTED_TYPES.split(',');
const EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp', 'pdf'];
const MB = 1024 * 1024;

/** A file waiting to be sent, with the address of its preview while the page is open. */
export interface Attachment {
  file: File;
  /** an object URL for pictures; null for PDFs, which show an icon */
  preview: string | null;
}

/** Why the file cannot go, said to the person, or null when it can. */
export function problemWith(file: File): string | null {
  if (!isAccepted(file)) {
    return `O arquivo "${file.name}" não é um print, uma foto nem um PDF. Mande uma imagem (JPG, PNG ou WebP) ou um PDF.`;
  }
  if (file.size === 0) {
    return `O arquivo "${file.name}" está vazio.`;
  }
  if (file.size > MAX_FILE_BYTES) {
    return `O arquivo "${file.name}" passa de 10 MB.`;
  }
  return null;
}

/**
 * Adds the picked files to the ones already there: the good ones go in up to the limit, and the first problem is
 * told, so one wrong file does not lose the others.
 */
export function addFiles(
  current: readonly File[],
  picked: readonly File[],
): { files: File[]; problem: string | null } {
  const files = [...current];
  let problem: string | null = null;
  for (const file of picked) {
    const reason =
      problemWith(file) ??
      (files.length >= MAX_FILES ? `Mande no máximo ${MAX_FILES} arquivos por vez.` : null);
    if (reason) {
      problem ??= reason;
    } else if (!files.some((kept) => sameFile(kept, file))) {
      files.push(file);
    }
  }
  return { files, problem };
}

export function isPdf(mediaType: string): boolean {
  return mediaType === 'application/pdf';
}

/** PDFs show an icon instead of a preview. */
export function isPdfFile(file: File): boolean {
  return isPdf(file.type) || (!file.type && /\.pdf$/i.test(file.name));
}

/** "850 KB", "2,4 MB". */
export function sizeLabel(bytes: number): string {
  if (bytes < MB) {
    return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  }
  return `${(bytes / MB).toFixed(1).replace('.', ',')} MB`;
}

function isAccepted(file: File): boolean {
  if (file.type) {
    return TYPES.includes(file.type);
  }
  // some file managers send no type; the API checks the bytes anyway
  return EXTENSIONS.includes(file.name.split('.').pop()?.toLowerCase() ?? '');
}

function sameFile(a: File, b: File): boolean {
  return a.name === b.name && a.size === b.size && a.lastModified === b.lastModified;
}
