/** "1 acerto seguido", "5 acertos seguidos". */
export function streakText(streak: number): string {
  return `${streak} ${streak === 1 ? 'acerto seguido' : 'acertos seguidos'}`;
}
