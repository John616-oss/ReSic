import assert from 'node:assert/strict';
import { test } from 'vitest';
import { deriveFallbackPalette, extractPaletteFromRgbSamples } from './artworkPalette';

test('extractPaletteFromRgbSamples selects a rich mid-tone accent and preserves AMOLED depth', () => {
  const palette = extractPaletteFromRgbSamples([
    { r: 10, g: 10, b: 10 },
    { r: 210, g: 90, b: 130 },
    { r: 245, g: 245, b: 245 },
  ]);
  assert.match(palette.primary, /^#[0-9a-f]{6}$/);
  assert.match(palette.secondary, /^#[0-9a-f]{6}$/);
  assert.notEqual(palette.accent, deriveFallbackPalette('').accent);
  assert.match(palette.accent, /^#[0-9a-f]{6}$/);
});

test('deriveFallbackPalette produces consistent hex colors for any track seed', () => {
  const a = deriveFallbackPalette('Take It Away - Tomorrow People');
  const b = deriveFallbackPalette('Take It Away - Tomorrow People');
  assert.deepEqual(a, b);
  assert.match(a.primary, /^#[0-9A-Fa-f]{6}$/);
});
