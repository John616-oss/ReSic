import type { AccentColor } from '../types/music';

export interface AccentTokens {
  text: string;
  bg: string;
  bgSoft: string;
  border: string;
  ring: string;
  bar: string;
}

export function getAccentTokens(accent: AccentColor): AccentTokens {
  switch (accent) {
    case 'blue':
      return {
        text: 'text-sky-400',
        bg: 'bg-sky-500 text-slate-950 hover:bg-sky-400',
        bgSoft: 'bg-sky-500/15 text-sky-300 border-sky-400/25',
        border: 'border-sky-400/40',
        ring: 'focus-visible:ring-sky-400',
        bar: 'bg-sky-400',
      };
    case 'silver':
      return {
        text: 'text-zinc-200',
        bg: 'bg-zinc-100 text-zinc-950 hover:bg-white',
        bgSoft: 'bg-zinc-200/15 text-zinc-100 border-zinc-300/25',
        border: 'border-zinc-300/40',
        ring: 'focus-visible:ring-zinc-300',
        bar: 'bg-zinc-200',
      };
    case 'violet':
    default:
      return {
        text: 'text-violet-400',
        bg: 'bg-violet-500 text-white hover:bg-violet-400',
        bgSoft: 'bg-violet-500/15 text-violet-300 border-violet-400/25',
        border: 'border-violet-400/40',
        ring: 'focus-visible:ring-violet-400',
        bar: 'bg-violet-400',
      };
  }
}

export function getGlassStyle(intensity: number): React.CSSProperties {
  const alpha = (0.03 + (intensity / 100) * 0.06).toFixed(3);
  const blurPx = Math.round(10 + (intensity / 100) * 18);
  return {
    backgroundColor: `rgba(255, 255, 255, ${alpha})`,
    backdropFilter: `blur(${blurPx}px)`,
    WebkitBackdropFilter: `blur(${blurPx}px)`,
  };
}
