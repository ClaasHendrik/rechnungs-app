#!/usr/bin/env python3
"""
Scanner spike (test tool, never shipped): reads a handwritten page with TrOCR (ONNX, encoder + merged decoder) line by
line. Line finding: background-flattened image, dark-ink row profile (ruled notebook lines are lighter and thin), then
each line is cut at wide horizontal gaps into chunks no wider than ~6x their height (TrOCR squeezes every input to
384x384, so whole lines get unreadable).

Usage: trocr_lines.py <model-dir> <image> [<image> ...]   → prints chunks per line and writes <image>.trocr.txt
Needs: pip onnxruntime pillow numpy.
"""
import sys, time
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter, ImageOps
import onnxruntime as ort
import json


def flatten(im):
    g = im.convert("L").filter(ImageFilter.MedianFilter(3))
    bg = g.filter(ImageFilter.GaussianBlur(25))
    a = np.asarray(g, dtype=np.float32) / np.maximum(np.asarray(bg, dtype=np.float32), 1) * 235
    return ImageOps.autocontrast(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)), cutoff=1)


def segments(mask_1d, min_gap, min_len):
    out, start, gap = [], None, 0
    for i, v in enumerate(mask_1d):
        if v:
            if start is None: start = i
            gap = 0
        elif start is not None:
            gap += 1
            if gap >= min_gap:
                if i - gap + 1 - start >= min_len: out.append((start, i - gap + 1))
                start, gap = None, 0
    if start is not None and len(mask_1d) - start >= min_len: out.append((start, len(mask_1d)))
    return out


def chunks(img):
    a = np.asarray(img)
    ink = a < 110
    rows = np.convolve(ink.sum(1), np.ones(5) / 5, mode="same") > max(6, a.shape[1] * 0.006)
    prof = np.convolve(ink.sum(1), np.ones(5) / 5, mode="same")
    bands = segments(rows, min_gap=4, min_len=18)
    # Lines that touch (cursive descenders) give one tall band: split at the weakest row until bands are line-sized.
    med = float(np.median([e - b0 for b0, e in bands])) if bands else 0
    split = []
    while bands:
        t0, t1 = bands.pop(0)
        if med and (t1 - t0) > 1.6 * med:
            lo, hi = t0 + int(0.35 * med), t1 - int(0.35 * med)
            cut = lo + int(np.argmin(prof[lo:hi])) if hi > lo else (t0 + t1) // 2
            bands[:0] = [(t0, cut), (cut, t1)]
        else:
            split.append((t0, t1))
    out = []
    for (y0, y1) in split:
        y0, y1 = max(0, y0 - 8), min(a.shape[0], y1 + 8)
        cols = ink[y0:y1].sum(0) > 0
        h = y1 - y0
        parts = segments(cols, min_gap=max(25, h // 2), min_len=6)
        line, cur = [], None
        for (x0, x1) in parts:
            if cur and (x1 - cur[0]) <= 6 * h: cur = (cur[0], x1)
            else:
                if cur: line.append(cur)
                cur = (x0, x1)
        if cur: line.append(cur)
        out.append([(max(0, x0 - 10), y0, min(a.shape[1], x1 + 10), y1) for (x0, x1) in line])
    return out


class TrOCR:
    def __init__(self, d, quantized=True):
        q = "_quantized" if quantized else ""
        self.enc = ort.InferenceSession(f"{d}/onnx/encoder_model{q}.onnx")
        self.dec = ort.InferenceSession(f"{d}/onnx/decoder_model_merged{q}.onnx")
        model = json.load(open(f"{d}/tokenizer.json"))["model"]
        vocab = model["vocab"]
        # BPE vocab is a dict token→id; Unigram vocab is a list of [token, score].
        self.itos = {v: k for k, v in vocab.items()} if isinstance(vocab, dict) else {i: t[0] for i, t in enumerate(vocab)}
        self.past = [i.name for i in self.dec.get_inputs() if i.name.startswith("past_key_values")]

    def read(self, crop):
        x = np.asarray(crop.convert("RGB").resize((384, 384), Image.BICUBIC), dtype=np.float32) / 255.0
        x = ((x - 0.5) / 0.5).transpose(2, 0, 1)[None]
        hs = self.enc.run(None, {"pixel_values": x})[0]
        ids = [2]
        past = {n: np.zeros((1, 8, 0, 32), np.float32) for n in self.past}
        first = True
        for _ in range(64):
            feed = {"input_ids": np.array([[ids[-1]]], np.int64), "encoder_hidden_states": hs,
                    "use_cache_branch": np.array([not first]), **past}
            outs = self.dec.run(None, feed)
            nxt = int(outs[0][0, -1].argmax())
            names = [o.name for o in self.dec.get_outputs()]
            new = dict(zip(names, outs))
            for n in self.past:
                p = n.replace("past_key_values", "present")
                if first or ".decoder." in n: past[n] = new[p]
            first = False
            if nxt == 2: break
            ids.append(nxt)
        toks = [self.itos.get(i, "") for i in ids[1:] if i > 3]
        return "".join(toks).replace("\u2581", " ").replace("\u0120", " ").strip()


def main(model_dir, *images):
    m = TrOCR(model_dir)
    for f in images:
        img = flatten(Image.open(f))
        t0, lines = time.time(), []
        for line in chunks(img):
            lines.append("  ".join(m.read(img.crop(b)) for b in line))
        Path(f + ".trocr.txt").write_text("\n".join(lines) + "\n")
        print(f"== {f} ({time.time() - t0:.1f} s, {len(lines)} lines)")
        print("\n".join(lines))


if __name__ == "__main__":
    main(*sys.argv[1:])
