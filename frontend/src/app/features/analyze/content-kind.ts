/** What the pasted text looks like, decided on the phone as the user pastes (RF01). */
export type ContentKind = 'empty' | 'boleto' | 'pix' | 'link' | 'message';

export const KIND_LABELS: Record<Exclude<ContentKind, 'empty'>, string> = {
  boleto: 'Parece um boleto',
  pix: 'Parece um Pix copia e cola',
  link: 'Parece um link',
  message: 'Parece uma mensagem',
};

export const KIND_ICONS: Record<Exclude<ContentKind, 'empty'>, string> = {
  boleto: 'barcode',
  pix: 'qr_code_2',
  link: 'link',
  message: 'chat',
};

const SEPARATORS = /[\s.-]/g;
const ONLY_DIGITS = /^\d+$/;
const URL_LIKE = /^(https?:\/\/|www\.)\S+$/i;
const DOMAIN_LIKE = /^[a-z0-9-]+(\.[a-z0-9-]+)+(\/\S*)?$/i;

export function detectKind(text: string): ContentKind {
  const trimmed = text.trim();
  if (!trimmed) {
    return 'empty';
  }
  if (trimmed.startsWith('000201') && /br\.gov\.bcb\.pix/i.test(trimmed)) {
    return 'pix';
  }
  if (looksLikeBoleto(trimmed.replace(SEPARATORS, ''))) {
    return 'boleto';
  }
  if (URL_LIKE.test(trimmed) || DOMAIN_LIKE.test(trimmed)) {
    return 'link';
  }
  return 'message';
}

function looksLikeBoleto(digits: string): boolean {
  if (!ONLY_DIGITS.test(digits)) {
    return false;
  }
  return (
    digits.length === 47 || digits.length === 44 || (digits.length === 48 && digits.startsWith('8'))
  );
}
