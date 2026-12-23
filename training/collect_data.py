import csv
import os
from collections import Counter

import cv2
import mediapipe as mp
import numpy as np
from mediapipe.tasks import python as mp_python
from mediapipe.tasks.python import vision

from signs import SIGNS

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL_PATH = os.path.join(
    HERE, "..", "app", "src", "main", "assets", "hand_landmarker.task"
)
DATA_DIR = os.path.join(HERE, "data")
CSV_PATH = os.path.join(DATA_DIR, "landmarks.csv")

# Bilgisayarin kendi kamerasi genelde 0'dir. Camo icin 1 veya 2 dene.
CAMERA_INDEX = 0
# Her isaretten kaydedilecek ornek sayisi
TARGET_PER_SIGN = 1000
# Kayit acikken her N karede bir ornek alinir
SAVE_EVERY_N_FRAMES = 3

HAND_CONNECTIONS = [
    (0, 1), (1, 2), (2, 3), (3, 4),
    (0, 5), (5, 6), (6, 7), (7, 8),
    (5, 9), (9, 10), (10, 11), (11, 12),
    (9, 13), (13, 14), (14, 15), (15, 16),
    (13, 17), (17, 18), (18, 19), (19, 20),
    (0, 17),
]


def csv_header():
    columns = ["label"]
    for i in range(21):
        columns += [f"x{i}", f"y{i}", f"z{i}"]
    return columns


def load_counts():
    counts = Counter()
    if os.path.exists(CSV_PATH):
        with open(CSV_PATH, newline="", encoding="utf-8") as f:
            reader = csv.reader(f)
            next(reader, None)
            for row in reader:
                if row:
                    counts[row[0]] += 1
    return counts


def put_text(img, text, y, color=(0, 255, 0), scale=0.6):
    cv2.putText(img, text, (10, y), cv2.FONT_HERSHEY_SIMPLEX, scale, color, 2)


def draw_hand(display, norm_points):
    """Goruntu aynali gosterildigi icin x koordinati ters cevrilerek cizilir."""
    h, w = display.shape[:2]
    pts = [(int((1 - x) * w), int(y * h)) for x, y in norm_points]
    for a, b in HAND_CONNECTIONS:
        cv2.line(display, pts[a], pts[b], (0, 255, 0), 2)
    for p in pts:
        cv2.circle(display, p, 4, (0, 0, 255), -1)


def main():
    if not os.path.exists(MODEL_PATH):
        print(f"Model dosyasi bulunamadi: {MODEL_PATH}")
        return

    os.makedirs(DATA_DIR, exist_ok=True)

    options = vision.HandLandmarkerOptions(
        base_options=mp_python.BaseOptions(model_asset_path=MODEL_PATH),
        num_hands=1,
        min_hand_detection_confidence=0.5,
        min_hand_presence_confidence=0.5,
        min_tracking_confidence=0.5,
    )
    landmarker = vision.HandLandmarker.create_from_options(options)

    counts = load_counts()
    new_file = not os.path.exists(CSV_PATH)
    csv_file = open(CSV_PATH, "a", newline="", encoding="utf-8")
    writer = csv.writer(csv_file)
    if new_file:
        writer.writerow(csv_header())

    cap = cv2.VideoCapture(CAMERA_INDEX, cv2.CAP_DSHOW)
    if not cap.isOpened():
        print(f"Kamera acilamadi (index={CAMERA_INDEX}). Baska bir index dene.")
        return

    index = 0
    recording = False
    frame_no = 0
    message = ""
    print("r: kaydi baslat/durdur  n: sonraki isaret  p: onceki isaret  q: cikis")

    while True:
        ok, frame = cap.read()
        if not ok:
            print("Kare okunamadi.")
            break

        h, w = frame.shape[:2]
        rgb = np.ascontiguousarray(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
        image = mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb)
        result = landmarker.detect(image)

        sign_id, _, hint = SIGNS[index]
        display = cv2.flip(frame, 1)
        found = bool(result.hand_landmarks)

        if found:
            hand = result.hand_landmarks[0]
            draw_hand(display, [(p.x, p.y) for p in hand])

            if recording and frame_no % SAVE_EVERY_N_FRAMES == 0:
                # Piksel koordinati: en boy orani bozulmasin diye x*w, y*h, z*w
                row = [sign_id]
                for p in hand:
                    row += [round(p.x * w, 3), round(p.y * h, 3), round(p.z * w, 3)]
                writer.writerow(row)
                csv_file.flush()
                counts[sign_id] += 1
                if counts[sign_id] >= TARGET_PER_SIGN:
                    recording = False
                    message = "Bu isaret tamam! n ile siradakine gec."
        frame_no += 1

        put_text(display, f"Isaret {index + 1}/{len(SIGNS)}: {sign_id}", 25, scale=0.7)
        put_text(display, f"El sekli: {hint}", 55, (255, 255, 255))
        state = "ACIK" if recording else "KAPALI"
        color = (0, 0, 255) if recording else (0, 255, 0)
        put_text(display, f"Kayit: {state}   {counts[sign_id]}/{TARGET_PER_SIGN}", 85, color)
        if not found:
            put_text(display, "El bulunamadi", 115, (0, 165, 255))
        if message:
            put_text(display, message, 145, (0, 255, 255))
        put_text(display, "r: kayit  n/p: isaret  q: cikis", display.shape[0] - 15,
                 (200, 200, 200), 0.5)

        cv2.imshow("Veri toplama", display)

        key = cv2.waitKey(1) & 0xFF
        if key == ord("q"):
            break
        elif key == ord("r"):
            if counts[sign_id] >= TARGET_PER_SIGN:
                message = "Bu isaret zaten tamam, n ile siradakine gec."
            else:
                recording = not recording
                message = ""
        elif key == ord("n"):
            index = (index + 1) % len(SIGNS)
            recording = False
            message = ""
        elif key == ord("p"):
            index = (index - 1) % len(SIGNS)
            recording = False
            message = ""

    cap.release()
    landmarker.close()
    csv_file.close()
    cv2.destroyAllWindows()
    print("Kayit sayilari:")
    for sid, _, _ in SIGNS:
        print(f"  {sid}: {counts[sid]}")


if __name__ == "__main__":
    main()
