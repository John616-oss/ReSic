import type { EqualizerSettings, Song } from '../types/music';
import { EQ_FREQUENCIES } from '../utils/musicEngine';

type TimeCallback = (currentTimeSec: number, durationSec: number) => void;
type EndedCallback = () => void;

export class ReSicAudioEngine {
  private ctx: AudioContext | null = null;
  private audioEl: HTMLAudioElement | null = null;
  private mediaSource: MediaElementAudioSourceNode | null = null;
  private eqNodes: BiquadFilterNode[] = [];
  private bassNode: BiquadFilterNode | null = null;
  private virtualizerDelay: DelayNode | null = null;
  private virtualizerGain: GainNode | null = null;
  private pannerNode: StereoPannerNode | null = null;
  private masterGain: GainNode | null = null;
  private synthGain: GainNode | null = null;

  private currentSong: Song | null = null;
  private isPlayingState = false;
  private synthPositionSec = 0;
  private synthTimer: number | null = null;
  private synthStepIndex = 0;
  private lastTickMs = 0;

  private onTimeUpdate: TimeCallback = () => {};
  private onEnded: EndedCallback = () => {};
  private eqSettings: EqualizerSettings;

  constructor(initialEq: EqualizerSettings) {
    this.eqSettings = initialEq;
  }

  public setCallbacks(onTimeUpdate: TimeCallback, onEnded: EndedCallback) {
    this.onTimeUpdate = onTimeUpdate;
    this.onEnded = onEnded;
  }

  private ensureContext(): AudioContext {
    if (!this.ctx) {
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      this.ctx = new AudioCtx();

      this.eqNodes = EQ_FREQUENCIES.map((freq, idx) => {
        const filter = this.ctx!.createBiquadFilter();
        filter.type = idx === 0 ? 'lowshelf' : idx === EQ_FREQUENCIES.length - 1 ? 'highshelf' : 'peaking';
        filter.frequency.value = freq;
        filter.Q.value = 1.1;
        filter.gain.value = 0;
        return filter;
      });

      this.bassNode = this.ctx.createBiquadFilter();
      this.bassNode.type = 'lowshelf';
      this.bassNode.frequency.value = 85;
      this.bassNode.gain.value = 0;

      this.virtualizerDelay = this.ctx.createDelay(0.1);
      this.virtualizerDelay.delayTime.value = 0.014;
      this.virtualizerGain = this.ctx.createGain();
      this.virtualizerGain.gain.value = 0;

      this.pannerNode = this.ctx.createStereoPanner();
      this.masterGain = this.ctx.createGain();
      this.masterGain.gain.value = 0.85;

      this.synthGain = this.ctx.createGain();
      this.synthGain.gain.value = 0.45;

      // Build processing chain: input -> eqNodes -> bassNode -> panner -> masterGain -> destination
      for (let i = 0; i < this.eqNodes.length - 1; i += 1) {
        this.eqNodes[i].connect(this.eqNodes[i + 1]);
      }
      this.eqNodes[this.eqNodes.length - 1].connect(this.bassNode);
      this.bassNode.connect(this.pannerNode);
      // Subtle spatial virtualizer parallel send
      this.bassNode.connect(this.virtualizerDelay);
      this.virtualizerDelay.connect(this.virtualizerGain);
      this.virtualizerGain.connect(this.pannerNode);

      this.pannerNode.connect(this.masterGain);
      this.masterGain.connect(this.ctx.destination);

      this.synthGain.connect(this.eqNodes[0]);

      this.audioEl = new Audio();
      this.audioEl.crossOrigin = 'anonymous';
      this.audioEl.preload = 'metadata';
      this.audioEl.addEventListener('timeupdate', () => {
        if (this.currentSong?.sourceKind === 'local-file' && this.audioEl) {
          const dur = Number.isFinite(this.audioEl.duration) && this.audioEl.duration > 0
            ? this.audioEl.duration
            : this.currentSong.duration;
          this.onTimeUpdate(this.audioEl.currentTime, dur);
        }
      });
      this.audioEl.addEventListener('ended', () => {
        if (this.currentSong?.sourceKind === 'local-file') {
          this.isPlayingState = false;
          this.onEnded();
        }
      });

      this.mediaSource = this.ctx.createMediaElementSource(this.audioEl);
      this.mediaSource.connect(this.eqNodes[0]);

      this.applyEqualizer(this.eqSettings);
    }
    if (this.ctx.state === 'suspended') {
      void this.ctx.resume();
    }
    return this.ctx;
  }

  public applyEqualizer(eq: EqualizerSettings) {
    this.eqSettings = eq;
    if (!this.ctx) return;

    this.eqNodes.forEach((node, idx) => {
      node.gain.setTargetAtTime(eq.enabled ? eq.bands[idx] ?? 0 : 0, this.ctx!.currentTime, 0.03);
    });

    if (this.bassNode) {
      const bassDb = eq.enabled ? (eq.bassBoost / 100) * 10 : 0;
      this.bassNode.gain.setTargetAtTime(bassDb, this.ctx.currentTime, 0.03);
    }

    if (this.virtualizerGain) {
      const wet = eq.enabled ? (eq.virtualizer / 100) * 0.28 : 0;
      this.virtualizerGain.gain.setTargetAtTime(wet, this.ctx.currentTime, 0.03);
    }

    if (this.pannerNode) {
      this.pannerNode.pan.setTargetAtTime(eq.balance, this.ctx.currentTime, 0.03);
    }

    if (this.audioEl) {
      this.audioEl.playbackRate = eq.playbackSpeed;
    }
  }

  public async loadAndPlay(song: Song, startSec = 0, autoPlay = true) {
    this.stopSynthLoop();
    this.currentSong = song;

    if (song.sourceKind === 'youtube-music') {
      if (this.audioEl) {
        this.audioEl.pause();
      }
      this.isPlayingState = autoPlay;
      this.updateMediaSession(song);
      return;
    }

    if (song.sourceKind === 'local-file' && song.audioUrl) {
      this.ensureContext();
      if (this.audioEl) {
        if (this.audioEl.src !== song.audioUrl) {
          this.audioEl.src = song.audioUrl;
        }
        this.audioEl.currentTime = Math.max(0, startSec);
        this.audioEl.playbackRate = this.eqSettings.playbackSpeed;
        if (autoPlay) {
          try {
            await this.audioEl.play();
            this.isPlayingState = true;
          } catch {
            this.isPlayingState = false;
          }
        } else {
          this.audioEl.pause();
          this.isPlayingState = false;
        }
      }
    } else {
      if (this.audioEl) {
        this.audioEl.pause();
      }
      this.synthPositionSec = Math.max(0, Math.min(startSec, song.duration));
      this.synthStepIndex = 0;
      this.onTimeUpdate(this.synthPositionSec, song.duration);
      if (autoPlay) {
        this.ensureContext();
        this.isPlayingState = true;
        this.startSynthLoop();
      } else {
        this.isPlayingState = false;
      }
    }

    this.updateMediaSession(song);
  }

  public async play() {
    if (!this.currentSong) return;
    if (this.currentSong.sourceKind === 'youtube-music') {
      this.isPlayingState = true;
      this.syncMediaSessionPlaybackState();
      return;
    }
    this.ensureContext();
    if (this.currentSong.sourceKind === 'local-file' && this.audioEl) {
      try {
        await this.audioEl.play();
        this.isPlayingState = true;
      } catch {
        this.isPlayingState = false;
      }
    } else {
      this.isPlayingState = true;
      this.startSynthLoop();
    }
    this.syncMediaSessionPlaybackState();
  }

  public pause() {
    this.isPlayingState = false;
    if (this.audioEl) {
      this.audioEl.pause();
    }
    this.stopSynthLoop();
    this.syncMediaSessionPlaybackState();
  }

  public seek(seconds: number) {
    if (!this.currentSong) return;
    if (this.currentSong.sourceKind === 'youtube-music') return;
    const clamped = Math.max(0, Math.min(seconds, this.currentSong.duration));
    if (this.currentSong.sourceKind === 'local-file' && this.audioEl) {
      this.audioEl.currentTime = clamped;
    } else {
      this.synthPositionSec = clamped;
      this.onTimeUpdate(this.synthPositionSec, this.currentSong.duration);
    }
  }

  private startSynthLoop() {
    this.stopSynthLoop();
    if (!this.currentSong) return;
    this.lastTickMs = performance.now();
    const bpm = this.currentSong.synthSeed?.tempoBpm ?? 84;
    const stepMs = Math.max(220, Math.round((60 / bpm / 2) * 1000));
    let nextNoteAt = performance.now();

    this.synthTimer = window.setInterval(() => {
      if (!this.isPlayingState || !this.currentSong) return;
      const now = performance.now();
      const deltaSec = ((now - this.lastTickMs) / 1000) * this.eqSettings.playbackSpeed;
      this.lastTickMs = now;
      this.synthPositionSec += deltaSec;

      if (this.synthPositionSec >= this.currentSong.duration) {
        this.synthPositionSec = this.currentSong.duration;
        this.onTimeUpdate(this.synthPositionSec, this.currentSong.duration);
        this.stopSynthLoop();
        this.isPlayingState = false;
        this.onEnded();
        return;
      }

      this.onTimeUpdate(this.synthPositionSec, this.currentSong.duration);

      if (now >= nextNoteAt && this.ctx && this.synthGain && this.ctx.state === 'running') {
        nextNoteAt = now + stepMs / Math.max(0.5, this.eqSettings.playbackSpeed);
        this.triggerSynthVoice(this.currentSong);
      }
    }, 100);
  }

  private triggerSynthVoice(song: Song) {
    if (!this.ctx || !this.synthGain) return;
    const seed = song.synthSeed ?? {
      rootHz: 220,
      scale: [0, 3, 7, 10, 14],
      tempoBpm: 84,
      timbre: 'warm-pad',
    };
    const degree = seed.scale[this.synthStepIndex % seed.scale.length];
    const octaveShift = this.synthStepIndex % 8 === 0 ? 0.5 : 1;
    const freq = seed.rootHz * Math.pow(2, degree / 12) * octaveShift;
    this.synthStepIndex += 1;

    const now = this.ctx.currentTime;
    const osc = this.ctx.createOscillator();
    const env = this.ctx.createGain();
    const filter = this.ctx.createBiquadFilter();

    if (seed.timbre === 'sub-pulse') {
      osc.type = 'triangle';
      filter.type = 'lowpass';
      filter.frequency.setValueAtTime(620, now);
    } else if (seed.timbre === 'analog-keys') {
      osc.type = 'sawtooth';
      filter.type = 'lowpass';
      filter.frequency.setValueAtTime(1100, now);
    } else if (seed.timbre === 'glass-arp') {
      osc.type = 'sine';
      filter.type = 'lowpass';
      filter.frequency.setValueAtTime(2400, now);
    } else {
      osc.type = 'sine';
      filter.type = 'lowpass';
      filter.frequency.setValueAtTime(900, now);
    }

    osc.frequency.setValueAtTime(freq, now);
    const dur = seed.timbre === 'warm-pad' ? 1.4 : 0.75;
    env.gain.setValueAtTime(0.0001, now);
    env.gain.linearRampToValueAtTime(0.14, now + 0.06);
    env.gain.exponentialRampToValueAtTime(0.0001, now + dur);

    osc.connect(filter);
    filter.connect(env);
    env.connect(this.synthGain);

    osc.start(now);
    osc.stop(now + dur + 0.05);
  }

  private stopSynthLoop() {
    if (this.synthTimer !== null) {
      window.clearInterval(this.synthTimer);
      this.synthTimer = null;
    }
  }

  private updateMediaSession(song: Song) {
    if (!('mediaSession' in navigator)) return;
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: song.title,
        artist: song.artist,
        album: song.album,
        artwork: [{ src: song.artwork, sizes: '512x512', type: 'image/jpeg' }],
      });
    } catch {
      // ignore unsupported MediaMetadata environments
    }
    this.syncMediaSessionPlaybackState();
  }

  private syncMediaSessionPlaybackState() {
    if (!('mediaSession' in navigator)) return;
    try {
      navigator.mediaSession.playbackState = this.isPlayingState ? 'playing' : 'paused';
    } catch {
      // ignore
    }
  }

  public registerMediaSessionHandlers(handlers: {
    onPlay: () => void;
    onPause: () => void;
    onNext: () => void;
    onPrev: () => void;
    onSeek: (pos: number) => void;
  }) {
    if (!('mediaSession' in navigator)) return;
    try {
      navigator.mediaSession.setActionHandler('play', handlers.onPlay);
      navigator.mediaSession.setActionHandler('pause', handlers.onPause);
      navigator.mediaSession.setActionHandler('nexttrack', handlers.onNext);
      navigator.mediaSession.setActionHandler('previoustrack', handlers.onPrev);
      navigator.mediaSession.setActionHandler('seekto', (details) => {
        if (typeof details.seekTime === 'number') {
          handlers.onSeek(details.seekTime);
        }
      });
    } catch {
      // ignore unsupported actions
    }
  }

  public dispose() {
    this.stopSynthLoop();
    if (this.audioEl) {
      this.audioEl.pause();
    }
    if (this.ctx) {
      void this.ctx.close();
    }
  }
}
