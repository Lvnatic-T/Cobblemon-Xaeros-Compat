import struct, sys, zlib

def png(path, rgba, border):
    w = h = 64
    rows = []
    for y in range(h):
        row = bytearray([0])
        for x in range(w):
            edge = x < 6 or y < 6 or x >= w - 6 or y >= h - 6
            row += bytes(border if edge else rgba)
        rows.append(bytes(row))
    raw = b"".join(rows)
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(data)

out = sys.argv[1]
png(out + "/cxi_test_layer.png", (230, 40, 40, 255), (255, 255, 255, 255))
png(out + "/cxi_test_pikachu.png", (40, 90, 230, 255), (255, 255, 0, 255))
print("ok")
