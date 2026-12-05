/** "1 acerto seguido", "5 acertos seguidos". */
export function streakText(streak: number): string {
  return `${streak} ${streak === 1 ? 'acerto seguido' : 'acertos seguidos'}`;
}

/** The guardian's line in "Aprender"; null when the count did not load. */
export function draftsText(drafts: number | null): string {
  if (drafts === null) {
    return 'Mensagens suspeitas da família viram cartas';
  }
  if (drafts === 0) {
    return 'Nenhum caso novo para revisar';
  }
  return drafts === 1 ? '1 caso para revisar' : `${drafts} casos para revisar`;
}

/** "Ainda tem um telefone e um e-mail na carta…", from the leftovers the server found; null when clean. */
export function leftoversText(leftovers: string[]): string | null {
  if (!leftovers.length) {
    return null;
  }
  const items =
    leftovers.length === 1
      ? leftovers[0]
      : `${leftovers.slice(0, -1).join(', ')} e ${leftovers[leftovers.length - 1]}`;
  return `Ainda tem ${items} na carta. Troque cada um por um marcador entre colchetes, como [telefone], antes de pôr no quiz.`;
}
