import csv
import json
import os

import numpy as np

from signs import SIGNS

HERE = os.path.dirname(os.path.abspath(__file__))
CSV_PATH = os.path.join(HERE, "data", "landmarks.csv")
OUT_PATH = os.path.join(
    HERE, "..", "app", "src", "main", "assets", "sign_model.json"
)

HIDDEN = 32
EPOCHS = 400
LEARNING_RATE = 0.1
SEED = 42


def normalize(row):
    pts = np.array(row, dtype=np.float64).reshape(21, 3)[:, :2]
    pts = pts - pts[0]
    scale = np.linalg.norm(pts[9])
    if scale < 1e-6:
        scale = 1.0
    return (pts / scale).reshape(-1)


def load_data():
    ids = [s[0] for s in SIGNS]
    X, y = [], []
    with open(CSV_PATH, newline="", encoding="utf-8") as f:
        reader = csv.reader(f)
        next(reader)
        for row in reader:
            if not row or row[0] not in ids:
                continue
            X.append(normalize([float(v) for v in row[1:]]))
            y.append(ids.index(row[0]))
    return np.array(X), np.array(y), ids


def augment(X, y, rng):
    """Aynalama (x isaretini cevir) ve kucuk gurultu ile veriyi cogaltir.
    Telefon on kamerasi ile PC kamerasi arasindaki farki azaltir."""
    mirrored = X.copy().reshape(len(X), 21, 2)
    mirrored[:, :, 0] *= -1
    mirrored = mirrored.reshape(len(X), -1)
    noisy = X + rng.normal(0, 0.01, X.shape)
    return np.vstack([X, mirrored, noisy]), np.concatenate([y, y, y])


def softmax(z):
    z = z - z.max(axis=1, keepdims=True)
    e = np.exp(z)
    return e / e.sum(axis=1, keepdims=True)


def forward(X, W1, b1, W2, b2):
    h = np.maximum(0, X @ W1 + b1)
    return h, softmax(h @ W2 + b2)


def main():
    rng = np.random.default_rng(SEED)
    X, y, ids = load_data()
    n_classes = len(ids)
    print(f"Ornek sayisi: {len(X)}, sinif sayisi: {n_classes}")

    train_idx, test_idx = [], []
    for c in range(n_classes):
        idx = np.where(y == c)[0]
        rng.shuffle(idx)
        cut = int(len(idx) * 0.8)
        train_idx += list(idx[:cut])
        test_idx += list(idx[cut:])
    Xtr, ytr = augment(X[train_idx], y[train_idx], rng)
    Xte, yte = X[test_idx], y[test_idx]

    n_in = X.shape[1]
    W1 = rng.normal(0, np.sqrt(2 / n_in), (n_in, HIDDEN))
    b1 = np.zeros(HIDDEN)
    W2 = rng.normal(0, np.sqrt(2 / HIDDEN), (HIDDEN, n_classes))
    b2 = np.zeros(n_classes)

    Y = np.eye(n_classes)[ytr]
    for epoch in range(1, EPOCHS + 1):
        h, p = forward(Xtr, W1, b1, W2, b2)
        d2 = (p - Y) / len(Xtr)
        gW2 = h.T @ d2
        gb2 = d2.sum(axis=0)
        d1 = (d2 @ W2.T) * (h > 0)
        gW1 = Xtr.T @ d1
        gb1 = d1.sum(axis=0)
        W1 -= LEARNING_RATE * gW1
        b1 -= LEARNING_RATE * gb1
        W2 -= LEARNING_RATE * gW2
        b2 -= LEARNING_RATE * gb2
        if epoch % 50 == 0:
            acc = (p.argmax(axis=1) == ytr).mean()
            print(f"Epoch {epoch}: egitim dogrulugu {acc:.3f}")

    _, p = forward(Xte, W1, b1, W2, b2)
    pred = p.argmax(axis=1)
    print(f"\nTest dogrulugu: {(pred == yte).mean():.3f}")

    print("\nKarisiklik tablosu (satir: gercek, sutun: tahmin)")
    cm = np.zeros((n_classes, n_classes), dtype=int)
    for t, q in zip(yte, pred):
        cm[t, q] += 1
    print("      " + " ".join(f"{i:3d}" for i in range(n_classes)))
    for i in range(n_classes):
        print(f"{i:3d}   " + " ".join(f"{v:3d}" for v in cm[i]) + f"   {ids[i]}")

    model = {
        "labels": [{"id": s[0], "word": s[1]} for s in SIGNS],
        "w1": W1.tolist(),
        "b1": b1.tolist(),
        "w2": W2.tolist(),
        "b2": b2.tolist(),
    }
    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False)
    print(f"\nModel yazildi: {os.path.abspath(OUT_PATH)}")


if __name__ == "__main__":
    main()