"""Offline conversion. See docs/Infrared.md for the pinned inputs and IR_LICENSES.md for license notices."""
import base64
import gzip
import hashlib
import json
import re
import struct
import sys
from pathlib import Path
from zipfile import ZipFile


def encode(hz, pulses, other=None):
    frames = [pulses]
    if other and other != pulses:
        frames.append(other)
    for frame in frames:
        if not (2 <= len(frame) <= 4096 and min(frame) > 0 and max(frame) <= 500000 and sum(frame) < 2000000):
            raise ValueError("pulse bounds")
    return str(hz) + ''.join(':' + ','.join(map(str, frame)) for frame in frames)


def irext(data, sub, key, flip=0):
    # IRext core decoder, ir_tv_control.c. Fixed items and encoded key bytes
    # share the index field. Do not read the key table for fixed items.
    pos = 20

    def take(fmt):
        nonlocal pos
        fields = struct.unpack_from('<' + fmt, data, pos)
        pos += struct.calcsize('<' + fmt)
        return fields

    counts = take('8B' if sub == 1 else '20B')
    step = 4 if sub == 2 else 2 if any(counts[6:8]) else 1
    cycles = [[take('BHH') for _ in range(n)] for n in counts]
    items = [take('4B') for _ in range(take('B')[0])]
    magic, width = take('4sB')
    if magic != b'irda' or not width or pos + width * (key+1) > len(data):
        raise ValueError("key table")
    out = []

    def emit(cycle):
        inverse, mark, space = cycle
        if inverse > 1:
            raise ValueError("polarity")
        for level in (inverse, 1-inverse):
            duration = (mark, space)[level]
            if not duration or (not out and level):
                continue
            if len(out) % 2 == level:
                out.append(duration)
            else:
                out[-1] += duration

    for bits, msb, mode, idx in items:
        if bits == 1:
            seq = cycles[idx]
            if idx == 5 and len(seq) == 2:
                seq = [seq[flip]]
            for cycle in seq:
                emit(cycle)
        else:
            if not (1 <= idx <= width and 0 < bits <= 8 and not bits % step):
                raise ValueError("bit width")
            byte = data[pos + key*width + idx-1] ^ (255 if mode == 1 else 0)
            for shift in range(0, bits, step):
                value = (byte >> (bits-step-shift if msb else shift)) & ((1 << step)-1)
                emit(cycles[4-value if value < 2 else value+4][0])
    return out


def smart(code, fmt, hz):
    if fmt == 'Raw':
        return encode(hz, [abs(x) for x in json.loads(code)])
    if fmt == 'Pronto':
        tag, freq, first, repeat, *times = [int(x, 16) for x in code.split()]
        if tag or len(times) != (first+repeat)*2:
            raise ValueError("Pronto")
        unit = freq * 0.241246
        return encode(round(1e6/unit), [round(t*unit) for t in times[:2*(first or repeat)]])
    if fmt != 'Base64':
        raise ValueError(fmt)
    packet = base64.b64decode(code + '=' * (-len(code) % 4), validate=True)
    tag, repeats, size = struct.unpack_from('<BBH', packet)
    if tag != 38 or size > len(packet)-4:
        raise ValueError("Broadlink header")
    pulses = []
    pos = 4
    while pos < size+4:
        v = packet[pos]
        pos += 1
        if not v:
            v, = struct.unpack_from('>H', packet, pos)
            pos += 2
        pulses.append(round(v*8192/269))
    if pos != size+4 or repeats > 10:
        raise ValueError("Broadlink payload")
    return encode(hz, pulses*(repeats+1))


def records(root):
    index = root/'CoriumCake_SimpleRemote_irext_index.json'
    archive = root/'complete.zip'
    for path, digest in [(archive,'2dccd7c5fdc09d68eda10e864f1dc9da16c6b0e79402b665440f3edd39e89f79'),
                         (index,'c8006a820d082689ba0c6e8aa895156b612e25f683f964254b23a2259158aa0f')]:
        if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(path)
    with ZipFile(archive) as z:
        for item in json.loads(index.read_bytes()):
            if item['ic'] not in (2, 9):
                continue
            tv = item['ic'] == 2
            name = item['file']
            brand = {'Chang HONG':'Changhong', 'Kongka':'Konka'}.get(item['brand'], item['brand'])
            data = z.read('irext-binaries_20260929/irda_'+name+'.bin')
            hz = 36000 if name.startswith(('saa3010','rc5','rc6','mibox-r8')) else 38000
            signals = []
            for k in ((7,8,1,0) if tv else (6,7,8,0)):
                if k not in item['k']:
                    signals.append('-')
                else:
                    signals.append(encode(hz, *(irext(data,item['sub'],k,i) for i in (0,1))))
            yield ['2','电视' if tv else '功放',brand,'IRext '+name,*signals]
    ids = {'电视':'1000 1001 1002 1003 1020 1040 1041 1042 1043 1060 1061 1062 1063 1080 1100 1180 1181 1240 1260 1300 1380 1440 1600 1620 1640 7020 7060',
           '功放':'1120 1121 1122 1123 1140 1400 1500 1520 1660 8100 9999',
           '音箱':'1160 1161 1162 1460 1461 1480', '回音壁':'1124 1280 1420 1421'}
    for kind, numbers in ids.items():
        for num in numbers.split():
            item = json.loads((root/'smart/codes/media_player'/(num+'.json')).read_bytes())
            c = item['commands']
            power = c.get('power') or (c.get('on') if c.get('on') == c.get('off') else None)
            hz = {'Sony':40000, 'Xiaomi':36000}.get(item['manufacturer'],38000)
            label = 'SmartIR '+num+' · '+', '.join(item['supportedModels'])
            yield ['3',kind,item['manufacturer'],label,
                   *(smart(v,item['commandsEncoding'],hz) if v else '-' for v in
                     (c['volumeUp'],c['volumeDown'],c.get('mute'),power))]


if __name__ == '__main__':
    rows = list(records(Path(sys.argv[1])))
    if len(rows) != 2229:
        raise ValueError(len(rows))
    with gzip.GzipFile('ir/additions.tsv.gz','wb',mtime=0) as out:
        for row in rows:
            out.write(('\t'.join(row)+'\n').encode())
