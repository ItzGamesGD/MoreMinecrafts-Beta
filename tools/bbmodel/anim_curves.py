#!/usr/bin/env python3
"""Curve authoring helpers for tools/bbmodel/add_animations.py.

Poses are still written as hand-picked keys, but every segment now carries an easing and the result is *baked* into
dense linear keys (BAKE_HZ per second, plus every authored key time exactly), so the runtime needs no new interpolation
(option A in the PR) and the 1-of-a-kind jumps of the old "4 keys, straight lines" data are gone.

Frames are tuples ``(t, x, y, z)`` or ``(t, x, y, z, ease)``; ``ease`` shapes the segment that ENDS at that key
(the same rule vanilla uses: the later key's interpolation applies). Eases: ``linear``, ``in`` (quadratic, accelerates
into the key), ``out`` (decelerates into the key), ``inout`` (cosine, default), ``hold`` (keeps the previous value until
the key), or ``("bezier", x1, y1, x2, y2)``.

Everything is deterministic (no randomness, no clocks).
"""
import math

BAKE_HZ = 60
SOLVE_HZ = 240  # resolution used when a filter (lag) needs a numeric pass
Vec = tuple


def _bezier_ease(x1, y1, x2, y2):
    def f(u):
        lo, hi = 0.0, 1.0
        for _ in range(40):
            m = (lo + hi) / 2
            x = 3 * (1 - m) ** 2 * m * x1 + 3 * (1 - m) * m ** 2 * x2 + m ** 3
            if x < u:
                lo = m
            else:
                hi = m
        m = (lo + hi) / 2
        return 3 * (1 - m) ** 2 * m * y1 + 3 * (1 - m) * m ** 2 * y2 + m ** 3
    return f


def ease_fn(name):
    if isinstance(name, tuple) and name[0] == "bezier":
        return _bezier_ease(*name[1:])
    return {
        "linear": lambda u: u,
        "in": lambda u: u * u,
        "out": lambda u: 1 - (1 - u) * (1 - u),
        "inout": lambda u: 0.5 - 0.5 * math.cos(math.pi * u),
        "in25": lambda u: u ** 2.5,  # the contact segment: faster than "in" at the end, still bounded acceleration
        "whip": lambda u: 0.5 - 0.5 * math.cos(math.pi * u ** 1.5),  # accelerates late, brakes smoothly (heavy body)
        "hold": lambda u: 1.0 if u >= 1.0 else 0.0,
    }[name]


class Track:
    """A function of time returning an (x, y, z) offset. Supports +, scalar *, shifting and filtering."""

    def __init__(self, fn, key_times=()):
        self.fn = fn
        self.key_times = list(key_times)  # authored key times; baked exactly so hit/impact frames never move

    def __call__(self, t):
        return self.fn(t)

    def __add__(self, other):
        if not isinstance(other, Track):
            other = const(*other) if other else const(0, 0, 0)
        return Track(lambda t: tuple(a + b for a, b in zip(self.fn(t), other.fn(t))), self.key_times + other.key_times)

    __radd__ = __add__

    def __mul__(self, k):
        k3 = (k, k, k) if not isinstance(k, tuple) else k
        return Track(lambda t: tuple(a * b for a, b in zip(self.fn(t), k3)), self.key_times)

    __rmul__ = __mul__

    def shift(self, dt):
        """Delay by dt seconds (the value before dt is the first value)."""
        return Track(lambda t: self.fn(max(0.0, t - dt)) if dt >= 0 else self.fn(t - dt), [k + dt for k in self.key_times])

    def lag(self, delay, tau, length):
        """Follow-through: this track delayed by `delay` and smoothed by a one-pole filter of time constant `tau`."""
        n = int(length * SOLVE_HZ) + 1
        dt = 1.0 / SOLVE_HZ
        src = [self.fn(max(0.0, i * dt - delay)) for i in range(n)]
        out = [src[0]]
        a = 1.0 if tau <= 0 else 1.0 - math.exp(-dt / tau)
        for i in range(1, n):
            out.append(tuple(o + a * (s - o) for o, s in zip(out[-1], src[i])))

        def f(t):
            x = min(max(t * SOLVE_HZ, 0.0), n - 1.0)
            i = int(x)
            j = min(i + 1, n - 1)
            w = x - i
            return tuple(p + (q - p) * w for p, q in zip(out[i], out[j]))
        return Track(f)


def const(x=0.0, y=0.0, z=0.0):
    return Track(lambda t: (x, y, z))


ZERO = const()


def curve(*frames, ease="inout"):
    """Eased keyframe curve. The first frame's ease is ignored; later ones default to `ease`."""
    fr = sorted(((f[0], tuple(f[1:4]), f[4] if len(f) > 4 else ease) for f in frames), key=lambda f: f[0])

    def f(t):
        if t <= fr[0][0]:
            return fr[0][1]
        for (t0, v0, _), (t1, v1, e) in zip(fr, fr[1:]):
            if t <= t1:
                if t1 <= t0:
                    return v1
                w = ease_fn(e)((t - t0) / (t1 - t0))
                return tuple(a + (b - a) * w for a, b in zip(v0, v1))
        return fr[-1][1]
    return Track(f, [x[0] for x in fr])


def bump(t0, t1, vec):
    """Smooth additive pulse (sin^2 window) of peak `vec` between t0 and t1; zero value AND slope at both ends."""
    def f(t):
        if t <= t0 or t >= t1:
            return (0.0, 0.0, 0.0)
        w = math.sin(math.pi * (t - t0) / (t1 - t0)) ** 2
        return tuple(c * w for c in vec)
    return Track(f, [t0, t1])


def anticipate(track, start, duration, amount):
    """Small move AGAINST the coming motion before `start`+duration (amount is a vec in the opposite direction)."""
    return track + bump(start, start + duration, amount)


def overshoot(track, at, amount, settle):
    """After the contact at `at`, drift past the strike pose by `amount` (vec) and settle back within `settle` s."""
    return track + bump(at, at + settle, amount)


def breathe(track, amp, period, t0, t1, phase=0.0, axes=(1, 0, 0)):
    """Fade-in/out slow sinusoid (amp degrees or px per axis mask) on top of a held pose between t0 and t1."""
    def f(t):
        if t <= t0 or t >= t1:
            return (0.0, 0.0, 0.0)
        env = math.sin(math.pi * (t - t0) / (t1 - t0)) ** 0.5  # soft but never abrupt at the ends
        env = min(1.0, env * 1.0)
        s = amp * env * math.sin(2 * math.pi * (t - t0) / period + phase)
        return tuple(s * a for a in axes)
    return track + Track(f, [t0, t1])


def tremor(track, amp, hz, t0, t1, axes=(0, 0, 1), ramp=0.12):
    """Smooth curved shake (replaces the zig-zag shake()): sum of two incommensurate sines with soft ramps."""
    def f(t):
        if t <= t0 or t >= t1:
            return (0.0, 0.0, 0.0)
        env = min(1.0, (t - t0) / ramp, (t1 - t) / ramp)
        env = 0.5 - 0.5 * math.cos(math.pi * max(0.0, env))
        s = amp * env * (0.7 * math.sin(2 * math.pi * hz * (t - t0)) + 0.3 * math.sin(2 * math.pi * hz * 1.61 * (t - t0) + 1.1))
        return tuple(s * a for a in axes)
    return track + Track(f, [t0, t1])


def bake(track, length, extra_times=(), hz=BAKE_HZ):
    """-> [(t, (x, y, z))] on the hz grid plus every time in extra_times, with 3-decimal rounding."""
    times = {round(i / hz, 4) for i in range(int(length * hz + 1e-6) + 1)}
    times.add(round(length, 4))
    times.update(round(t, 4) for t in extra_times if 0 <= t <= length)
    times.update(round(t, 4) for t in track.key_times if 0 <= t <= length)
    out = []
    for t in sorted(times):
        out.append((t, tuple(round(c + 0.0, 3) for c in track(t))))
    return _thin(out)


def _thin(frames, tol=1e-3):
    """Drop interior keys that a straight line between neighbours reproduces exactly (keeps files small)."""
    if len(frames) < 3:
        return frames
    keep = [frames[0]]
    for i in range(1, len(frames) - 1):
        (t0, v0), (t1, v1), (t2, v2) = keep[-1], frames[i], frames[i + 1]
        w = (t1 - t0) / (t2 - t0) if t2 > t0 else 0
        if any(abs(a + (c - a) * w - b) > tol for a, b, c in zip(v0, v1, v2)):
            keep.append(frames[i])
    keep.append(frames[-1])
    return keep


def is_flat(frames):
    return all(all(abs(c) < 1e-6 for c in v) for _, v in frames)
