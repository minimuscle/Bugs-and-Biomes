"""Render short mono wildlife effects with Python and FFmpeg (libvorbis)."""
import json
from array import array
from math import sin, tau
from pathlib import Path
from random import Random
import subprocess

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/bugsandbiomes'
RATE = 44100
BUZZ = {'drone': 148, 'buzz': 215, 'whir': 305, 'hum': 86}
# Carrier, pulse rate, pulses per phrase, phrases, pause, noise fraction.
CALLS = {
    'chirp': (4380, 32, 4, 3, .21, .035),
    'trill': (1580, 48, 57, 1, 0, .09),
    'ticks': (6100, 27, 2, 7, .092, .8),
    'chirr': (3250, 66, 18, 3, .14, .48),
    'rasp': (4900, 83, 12, 5, .05, .9),
}


def render(name, take):
    rng = Random(name + str(take))
    samples = []
    if name in CALLS:
        freq, rate, pulses, phrases, pause, grit = CALLS[name]
        for phrase in range(phrases):
            if phrase:
                samples.extend([0] * int(RATE * pause * rng.uniform(.9, 1.1)))
            for pulse in range(pulses):
                length = int(RATE / rate * rng.uniform(.91, 1.09))
                gain = rng.uniform(.64, 1) * min(1, .45 + pulse * .23)
                pitch = freq * rng.uniform(.985, 1.015)
                last = 0
                for index in range(length):
                    progress = index / length
                    env = sin(tau * .5 * min(1, progress / .82)) ** 2
                    phase = tau * pitch * index / RATE * (1.012 - .012 * progress)
                    noise = rng.uniform(-1, 1)
                    samples.append(gain * env * ((1-grit)*sin(phase) + grit*(noise-last)*.65))
                    last = noise
    else:
        duration = rng.uniform(1.6, 2.05) if name == 'cicada' else rng.uniform(.66, 1.02)
        phase = 0
        for index in range(int(duration * RATE)):
            time = index / RATE
            progress = time / duration
            env = sin(tau * .5 * progress) ** .8
            noise = rng.uniform(-1, 1)
            if name == 'cicada':
                phase += tau / RATE * (1360 - 280 * max(0, (progress-.68)/.32) + 7*sin(tau*12*time))
                value = (.75 + .23*sin(tau*116*time)) * (sin(phase) + .19*sin(phase*2) + .21*noise)
            else:
                pitch = 1 + .055*sin(tau*progress) + .018*sin(tau*11*time) + .04*noise
                phase += tau / RATE * BUZZ[name] * pitch
                value = sum(sin(phase*k + .3*k*k) / k for k in range(1, 10))
                value = (value + .09*noise) * (.84 + .16*sin(tau*7*time))
            samples.append(value * env)
    scale = 22000 / max(map(abs, samples))
    return array('h', (int(value*scale) for value in samples)).tobytes()


if __name__ == '__main__':
    (ROOT / 'sounds/bug').mkdir(parents=True, exist_ok=True)
    for key, event in json.loads((ROOT / 'sounds.json').read_text()).items():
        for take, sound in enumerate(event['sounds']):
            output = ROOT / 'sounds' / (sound['name'].split(':')[1] + '.ogg')
            subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(RATE),
                            '-ac', '1', '-i', 'pipe:0', '-c:a', 'libvorbis', '-q:a', '5', output],
                           input=render(key.split('.')[-1], take), check=True)
