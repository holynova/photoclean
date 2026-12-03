export interface MonthVisualTheme {
  accent: string;
  pillBg: string;
  backdrop: string;
}

// Per-month palette matching FlipYear's white paper calendar spreads
export const MONTH_THEMES: Record<number, MonthVisualTheme> = {
  1: { accent: '#B84A4A', pillBg: '#F6E7E7', backdrop: 'radial-gradient(circle at 22% 18%, #341618 0%, #09090B 72%)' },
  2: { accent: '#C46888', pillBg: '#F6E9EE', backdrop: 'radial-gradient(circle at 22% 18%, #331926 0%, #09090B 72%)' },
  3: { accent: '#5D8C6A', pillBg: '#E8F2EB', backdrop: 'radial-gradient(circle at 22% 18%, #152B1E 0%, #09090B 72%)' },
  4: { accent: '#4F89A8', pillBg: '#E6F0F6', backdrop: 'radial-gradient(circle at 22% 18%, #132533 0%, #09090B 72%)' },
  5: { accent: '#5D92C4', pillBg: '#E7F0F9', backdrop: 'radial-gradient(circle at 22% 18%, #15273B 0%, #09090B 72%)' },
  6: { accent: '#488A78', pillBg: '#E4F2EE', backdrop: 'radial-gradient(circle at 22% 18%, #122B24 0%, #09090B 72%)' },
  7: { accent: '#8A5694', pillBg: '#F1E8F3', backdrop: 'radial-gradient(circle at 22% 18%, #2A1830 0%, #09090B 72%)' },
  8: { accent: '#D6704B', pillBg: '#F8ECE6', backdrop: 'radial-gradient(circle at 22% 18%, #381C14 0%, #09090B 72%)' },
  9: { accent: '#C28A48', pillBg: '#F6EFE4', backdrop: 'radial-gradient(circle at 22% 18%, #302212 0%, #09090B 72%)' },
  10: { accent: '#C45B43', pillBg: '#F6E8E4', backdrop: 'radial-gradient(circle at 22% 18%, #331713 0%, #09090B 72%)' },
  11: { accent: '#8B79A8', pillBg: '#EEECF4', backdrop: 'radial-gradient(circle at 22% 18%, #221B30 0%, #09090B 72%)' },
  12: { accent: '#5B7A9E', pillBg: '#E9EEF4', backdrop: 'radial-gradient(circle at 22% 18%, #162131 0%, #09090B 72%)' },
};

// Vivid protruding right-edge spine bands matching FlipYear's shelf books (cyan, yellow, red, green...)
export const YEAR_BAND_COLORS = [
  '#2EB85C', // bright green
  '#F5342A', // bright red
  '#F7C600', // bright yellow
  '#1AA3C4', // bright cyan
  '#9B6BFF', // bright violet
  '#FF8A00', // bright orange
];

export function getYearBandColor(year: number, customAccent?: string): string {
  // Prefer vivid FlipYear band colors by default
  if (customAccent && YEAR_BAND_COLORS.includes(customAccent)) return customAccent;
  return YEAR_BAND_COLORS[Math.abs(year) % YEAR_BAND_COLORS.length];
}
