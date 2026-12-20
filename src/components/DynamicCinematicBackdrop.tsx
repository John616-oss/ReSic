import React, { useEffect, useRef, useState } from 'react';
import type { ArtworkPalette } from '../utils/artworkPalette';

interface DynamicCinematicBackdropProps {
  palette: ArtworkPalette;
  fallbackPalette: ArtworkPalette;
  dynamicArtworkBg: boolean;
  animationsEnabled: boolean;
}

const BACKDROP_TRANSITION_MS = 650;

const paletteBackground = (palette: ArtworkPalette) =>
  `radial-gradient(circle at 18% 22%, ${palette.accent}AA 0%, ${palette.accent}00 50%), ` +
  `radial-gradient(circle at 84% 52%, ${palette.primary}B8 0%, ${palette.primary}00 54%), ` +
  `radial-gradient(circle at 46% 98%, ${palette.secondary}CC 0%, ${palette.secondary}00 58%)`;

export const DynamicCinematicBackdrop: React.FC<DynamicCinematicBackdropProps> = ({
  palette,
  fallbackPalette,
  dynamicArtworkBg,
  animationsEnabled,
}) => {
  const activePalette = dynamicArtworkBg ? palette : fallbackPalette;
  const activePaletteRef = useRef(activePalette);
  const [paletteLayers, setPaletteLayers] = useState({
    from: activePalette,
    to: activePalette,
  });
  const [incomingOpacity, setIncomingOpacity] = useState(1);

  useEffect(() => {
    const previous = activePaletteRef.current;
    activePaletteRef.current = activePalette;
    setPaletteLayers({ from: previous, to: activePalette });

    if (!animationsEnabled) {
      setIncomingOpacity(1);
      return;
    }

    setIncomingOpacity(0);
    const frame = window.requestAnimationFrame(() => setIncomingOpacity(1));
    const timeout = window.setTimeout(() => {
      setPaletteLayers({ from: activePalette, to: activePalette });
    }, BACKDROP_TRANSITION_MS);

    return () => {
      window.cancelAnimationFrame(frame);
      window.clearTimeout(timeout);
    };
  }, [
    activePalette.accent,
    activePalette.primary,
    activePalette.secondary,
    animationsEnabled,
  ]);

  const transition = animationsEnabled
    ? `opacity ${BACKDROP_TRANSITION_MS}ms ease`
    : 'none';

  return (
    <div
      aria-hidden="true"
      className="absolute inset-0 overflow-hidden pointer-events-none select-none bg-[#100C1C]"
    >
      <div
        className="absolute inset-0"
        style={{ background: paletteBackground(paletteLayers.from) }}
      />
      <div
        className="absolute inset-0"
        style={{
          background: paletteBackground(paletteLayers.to),
          opacity: incomingOpacity,
          transition,
        }}
      />
      <div className="absolute inset-0 bg-[#100C1C]/50" />
    </div>
  );
};

interface AudioReactiveVisualizerProps {
  isPlaying: boolean;
  animationsEnabled: boolean;
  getFrequencyBands?: (barCount: number) => number[] | null;
}

const BAR_COUNT = 14;
const DRAW_WIDTH = 74;
const DRAW_HEIGHT = 20;

export const AudioReactiveVisualizer: React.FC<AudioReactiveVisualizerProps> = ({
  isPlaying,
  animationsEnabled,
  getFrequencyBands,
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const context = canvas?.getContext('2d');
    if (!canvas || !context) return;

    const pixelRatio = window.devicePixelRatio || 1;
    canvas.width = Math.round(DRAW_WIDTH * pixelRatio);
    canvas.height = Math.round(DRAW_HEIGHT * pixelRatio);
    context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0);

    const roseBrush = context.createLinearGradient(0, 0, 0, DRAW_HEIGHT);
    roseBrush.addColorStop(0, '#FF79C6');
    roseBrush.addColorStop(1, '#FF2E93');
    const lilacBrush = context.createLinearGradient(0, 0, 0, DRAW_HEIGHT);
    lilacBrush.addColorStop(0, '#F5D0FE');
    lilacBrush.addColorStop(1, '#E879F9');

    let frame = 0;
    let startTime = 0;
    const draw = (timestamp: number) => {
      if (startTime === 0) startTime = timestamp;
      context.clearRect(0, 0, DRAW_WIDTH, DRAW_HEIGHT);

      const liveBands = isPlaying ? getFrequencyBands?.(BAR_COUNT) : null;
      for (let index = 0; index < BAR_COUNT; index += 1) {
        let fraction: number;
        if (!isPlaying) {
          fraction = 0.18;
        } else if (!animationsEnabled) {
          fraction = 0.55;
        } else if (liveBands?.length === BAR_COUNT) {
          fraction = Math.max(0.18, Math.min(1, liveBands[index] * 1.15));
        } else {
          const phase = (timestamp - startTime) / 180;
          fraction = Math.max(
            0.16,
            Math.min(
              0.98,
              0.45 +
                0.32 * Math.sin(phase + index * 0.72) +
                0.18 * Math.cos(phase * 1.65 - index * 0.45),
            ),
          );
        }

        const barWidth = 2.5;
        const barHeight = DRAW_HEIGHT * 0.9 * fraction;
        context.fillStyle = index % 2 === 0 ? roseBrush : lilacBrush;
        context.fillRect(
          index * 5.5,
          DRAW_HEIGHT - barHeight,
          barWidth,
          barHeight,
        );
      }

      if (isPlaying && animationsEnabled) {
        frame = window.requestAnimationFrame(draw);
      }
    };

    draw(0);
    if (isPlaying && animationsEnabled) {
      frame = window.requestAnimationFrame(draw);
    }

    return () => window.cancelAnimationFrame(frame);
  }, [isPlaying, animationsEnabled, getFrequencyBands]);

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      className="w-[74px] h-5 shrink-0"
      style={{ width: DRAW_WIDTH, height: DRAW_HEIGHT }}
    />
  );
};
