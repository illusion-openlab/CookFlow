#!/usr/bin/env python3
"""生成计时结束的闹铃音。

自己合成而不是用第三方素材：避免额外的授权问题，且完全可控。
输出 16-bit 单声道 22.05kHz WAV——厨房场景不需要高保真，小体积优先。

节奏刻意做成「三声一组 + 停顿」，与手机通知的单声区分开，
让人一听就知道是计时器而不是消息。
"""

import argparse
import math
import struct
import wave
from pathlib import Path

SAMPLE_RATE = 22_050
BEEP_HZ = 880.0            # A5，穿透力好又不刺耳
BEEP_SECONDS = 0.13
GAP_SECONDS = 0.09
GROUP_PAUSE_SECONDS = 0.55
BEEPS_PER_GROUP = 3
AMPLITUDE = 0.55           # 留足余量，避免削波
FADE_SECONDS = 0.012       # 淡入淡出，消除爆音


def _beep(frequency: float, seconds: float) -> list[float]:
    total = int(SAMPLE_RATE * seconds)
    fade = max(1, int(SAMPLE_RATE * FADE_SECONDS))
    samples = []
    for i in range(total):
        value = math.sin(2.0 * math.pi * frequency * i / SAMPLE_RATE)
        if i < fade:
            value *= i / fade
        elif i > total - fade:
            value *= (total - i) / fade
        samples.append(value * AMPLITUDE)
    return samples


def _silence(seconds: float) -> list[float]:
    return [0.0] * int(SAMPLE_RATE * seconds)


def build_pattern() -> list[float]:
    """一个完整循环单元：三声短鸣 + 停顿。MediaPlayer 循环播放它。"""
    samples: list[float] = []
    for index in range(BEEPS_PER_GROUP):
        samples += _beep(BEEP_HZ, BEEP_SECONDS)
        if index < BEEPS_PER_GROUP - 1:
            samples += _silence(GAP_SECONDS)
    samples += _silence(GROUP_PAUSE_SECONDS)
    return samples


def write_wav(dest: Path, samples: list[float]) -> int:
    dest.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(dest), "wb") as handle:
        handle.setnchannels(1)
        handle.setsampwidth(2)
        handle.setframerate(SAMPLE_RATE)
        frames = b"".join(
            struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767)) for s in samples
        )
        handle.writeframes(frames)
    return dest.stat().st_size


def main() -> int:
    parser = argparse.ArgumentParser(description="生成计时器闹铃音")
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args()
    samples = build_pattern()
    size = write_wav(args.out, samples)
    print(f"{args.out}: {size / 1024:.1f} KB, {len(samples) / SAMPLE_RATE:.2f}s")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
