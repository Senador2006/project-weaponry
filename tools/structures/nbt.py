"""Minimal reader/writer for gzipped NBT (structure files), no dependencies.

Tags are kept as (type, value) pairs so a file read and written back is byte-for-byte the same
data: compounds are dicts of name -> (type, value), lists are (element type, [values]).
"""
import gzip
import struct

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


class _Reader:
    def __init__(self, data):
        self.data = data
        self.pos = 0

    def take(self, n):
        out = self.data[self.pos:self.pos + n]
        self.pos += n
        return out

    def unpack(self, fmt):
        size = struct.calcsize(fmt)
        return struct.unpack(fmt, self.take(size))[0]

    def string(self):
        return self.take(self.unpack('>H')).decode('utf-8')

    def payload(self, tag):
        if tag == BYTE:
            return self.unpack('>b')
        if tag == SHORT:
            return self.unpack('>h')
        if tag == INT:
            return self.unpack('>i')
        if tag == LONG:
            return self.unpack('>q')
        if tag == FLOAT:
            return self.unpack('>f')
        if tag == DOUBLE:
            return self.unpack('>d')
        if tag == BYTE_ARRAY:
            return list(struct.unpack('>%db' % (n := self.unpack('>i')), self.take(n)))
        if tag == STRING:
            return self.string()
        if tag == LIST:
            element = self.unpack('>b')
            return element, [self.payload(element) for _ in range(self.unpack('>i'))]
        if tag == COMPOUND:
            out = {}
            while (child := self.unpack('>b')) != END:
                name = self.string()
                out[name] = (child, self.payload(child))
            return out
        if tag == INT_ARRAY:
            n = self.unpack('>i')
            return list(struct.unpack('>%di' % n, self.take(4 * n)))
        if tag == LONG_ARRAY:
            n = self.unpack('>i')
            return list(struct.unpack('>%dq' % n, self.take(8 * n)))
        raise ValueError('bad tag %d' % tag)


def _string(value):
    raw = value.encode('utf-8')
    return struct.pack('>H', len(raw)) + raw


def _payload(tag, value):
    if tag == BYTE:
        return struct.pack('>b', value)
    if tag == SHORT:
        return struct.pack('>h', value)
    if tag == INT:
        return struct.pack('>i', value)
    if tag == LONG:
        return struct.pack('>q', value)
    if tag == FLOAT:
        return struct.pack('>f', value)
    if tag == DOUBLE:
        return struct.pack('>d', value)
    if tag == BYTE_ARRAY:
        return struct.pack('>i', len(value)) + struct.pack('>%db' % len(value), *value)
    if tag == STRING:
        return _string(value)
    if tag == LIST:
        element, items = value
        return struct.pack('>bi', element if items else END, len(items)) + b''.join(_payload(element, v) for v in items)
    if tag == COMPOUND:
        return b''.join(struct.pack('>b', t) + _string(k) + _payload(t, v) for k, (t, v) in value.items()) + b'\0'
    if tag == INT_ARRAY:
        return struct.pack('>i', len(value)) + struct.pack('>%di' % len(value), *value)
    if tag == LONG_ARRAY:
        return struct.pack('>i', len(value)) + struct.pack('>%dq' % len(value), *value)
    raise ValueError('bad tag %d' % tag)


def load(path):
    """The root compound of a gzipped NBT file, as (name, compound)."""
    reader = _Reader(gzip.decompress(open(path, 'rb').read()))
    assert reader.unpack('>b') == COMPOUND
    name = reader.string()
    return name, reader.payload(COMPOUND)


def save(path, name, root):
    data = struct.pack('>b', COMPOUND) + _string(name) + _payload(COMPOUND, root)
    with open(path, 'wb') as f:
        f.write(gzip.compress(data, mtime=0))
