export interface ArtworkPalette {
  primary: string;
  secondary: string;
  accent: string;
}

const FALLBACK_PALETTES: ArtworkPalette[] = [
  { primary: '#3E1C2A', secondary: '#1B1120', accent: '#F4A6B8' },
  { primary: '#2F1D32', secondary: '#131122', accent: '#E89AB0' },
  { primary: '#442029', secondary: '#1D1418', accent: '#F2A3B3' },
  { primary: '#2A2139', secondary: '#11131E', accent: '#DF9BB3' },
  { primary: '#3A1E24', secondary: '#1A1116', accent: '#F5AEB9' },
];

export function deriveFallbackPalette(seed: string): ArtworkPalette {
  let hash = 0;
  for (let i = 0; i < seed.length; i += 1) {
    hash = (hash * 31 + seed.charCodeAt(i)) | 0;
  }
  const index = Math.abs(hash) % FALLBACK_PALETTES.length;
  return FALLBACK_PALETTES[index];
}

function rgbToHex(r: number, g: number, b: number): string {
  const toHex = (n: number) => Math.max(0, Math.min(255, Math.round(n))).toString(16).padStart(2, '0');
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`;
}

function darkenForAmoled(r: number, g: number, b: number, factor: number): string {
  // Keep extracted backdrop moody and AMOLED-friendly with a subtle dusty-rose warmth
  const mr = r * factor + 28 * (1 - factor);
  const mg = g * factor + 14 * (1 - factor);
  const mb = b * factor + 22 * (1 - factor);
  return rgbToHex(mr, mg, mb);
}

function brightenForBackdrop(r: number, g: number, b: number): string {
  const lift = 0.18;
  return rgbToHex(
    r + (255 - r) * lift,
    g + (255 - g) * lift,
    b + (255 - b) * lift,
  );
}

export function extractPaletteFromRgbSamples(
  samples: Array<{ r: number; g: number; b: number }>,
  seed = ''
): ArtworkPalette {
  if (samples.length === 0) return deriveFallbackPalette(seed);

  let bestScore = -1;
  let domR = 62;
  let domG = 28;
  let domB = 42;
  let accentScore = -1;
  let accentR = 244;
  let accentG = 166;
  let accentB = 184;

  let avgR = 0;
  let avgG = 0;
  let avgB = 0;

  for (const s of samples) {
    avgR += s.r;
    avgG += s.g;
    avgB += s.b;

    const maxC = Math.max(s.r, s.g, s.b);
    const minC = Math.min(s.r, s.g, s.b);
    const chroma = maxC - minC;
    const lum = 0.299 * s.r + 0.587 * s.g + 0.114 * s.b;
    // Prefer rich mid-tone colors (avoid pure black or pure white glare)
    const lumWeight = lum > 28 && lum < 225 ? 1.0 : 0.25;
    const score = (chroma + 24) * lumWeight;
    if (score > bestScore) {
      bestScore = score;
      domR = s.r;
      domG = s.g;
      domB = s.b;
    }

    const accentLumWeight = lum >= 42 && lum <= 238 ? 1 : 0.25;
    const candidateAccentScore = (chroma * 0.75 + lum * 0.25) * accentLumWeight;
    if (candidateAccentScore > accentScore) {
      accentScore = candidateAccentScore;
      accentR = s.r;
      accentG = s.g;
      accentB = s.b;
    }
  }

  avgR /= samples.length;
  avgG /= samples.length;
  avgB /= samples.length;

  return {
    primary: darkenForAmoled(domR, domG, domB, 0.42),
    secondary: darkenForAmoled(avgR, avgG, avgB, 0.22),
    accent: brightenForBackdrop(accentR, accentG, accentB),
  };
}

const paletteCache = new Map<string, ArtworkPalette>();

export async function extractDominantPalette(
  imageUrl: string,
  seedText = ''
): Promise<ArtworkPalette> {
  const cacheKey = `${imageUrl}::${seedText}`;
  const cached = paletteCache.get(cacheKey);
  if (cached) return cached;

  const fallback = deriveFallbackPalette(seedText || imageUrl);
  if (typeof window === 'undefined' || !imageUrl) {
    return fallback;
  }

  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.referrerPolicy = 'no-referrer';

    const finish = (palette: ArtworkPalette) => {
      paletteCache.set(cacheKey, palette);
      resolve(palette);
    };

    const timer = window.setTimeout(() => finish(fallback), 2500);

    img.onload = () => {
      window.clearTimeout(timer);
      try {
        const canvas = document.createElement('canvas');
        const size = 16;
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          finish(fallback);
          return;
        }
        ctx.drawImage(img, 0, 0, size, size);
        const data = ctx.getImageData(0, 0, size, size).data;
        const samples: Array<{ r: number; g: number; b: number }> = [];
        for (let i = 0; i < data.length; i += 4) {
          if (data[i + 3] >= 128) {
            samples.push({ r: data[i], g: data[i + 1], b: data[i + 2] });
          }
        }
        finish(extractPaletteFromRgbSamples(samples, seedText || imageUrl));
      } catch {
        // Canvas tainted by CORS on certain hosts -> graceful deterministic fallback
        finish(fallback);
      }
    };

    img.onerror = () => {
      window.clearTimeout(timer);
      finish(fallback);
    };

    img.src = imageUrl;
  });
}
