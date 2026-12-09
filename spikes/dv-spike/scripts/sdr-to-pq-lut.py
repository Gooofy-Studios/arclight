"""Writes a 3D LUT (.cube) mapping BT.709 SDR RGB to BT.2020 PQ RGB, SDR white at 203 nits (BT.2408)."""
import sys

SIZE = 33
SDR_WHITE_NITS = 203.0
BT709_TO_BT2020 = [
    [0.6274, 0.3293, 0.0433],
    [0.0691, 0.9195, 0.0114],
    [0.0164, 0.0880, 0.8956],
]


def main(path):
    with open(path, "w") as lut:
        lut.write(f"LUT_3D_SIZE {SIZE}\n")
        for b in range(SIZE):
            for g in range(SIZE):
                for r in range(SIZE):
                    rgb = [channel / (SIZE - 1) for channel in (r, g, b)]
                    lut.write(" ".join(f"{value:.6f}" for value in sdr_to_pq(rgb)) + "\n")


def sdr_to_pq(rgb):
    linear = [value ** 2.4 for value in rgb]
    wide = [sum(row[i] * linear[i] for i in range(3)) for row in BT709_TO_BT2020]
    return [pq_encode(value * SDR_WHITE_NITS) for value in wide]


def pq_encode(nits):
    m1, m2, c1, c2, c3 = 0.1593017578125, 78.84375, 0.8359375, 18.8515625, 18.6875
    y = max(nits, 0) / 10000
    return ((c1 + c2 * y ** m1) / (1 + c3 * y ** m1)) ** m2


main(sys.argv[1])
