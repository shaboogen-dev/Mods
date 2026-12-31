"""Writes Bitwig's document format for a Grid module (.bwmodule), from objects declared in Python.

A document is a 42-byte ASCII header, the metadata object, 5000 spaces and a newline, then the body
object. Serialization format 2 is plain (not encrypted). Objects are a class ID followed by fields
(field ID, type tag, value) and a 0; references to an object are its position in the section,
counting objects depth-first from 1 in the order they are written.

The class and field IDs are the numbers of Bitwig's document schema. Nothing of Bitwig's is copied:
every object here is declared by us.
"""
from __future__ import annotations

import struct
import uuid as _uuid

# Type tags.
BYTE, INT16, INT32, INT64, BOOL, FLOAT, DOUBLE, STRING, OBJECT, NULL, REF = 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
BYTE_ARRAY, OBJECT_LIST, UUID, COLOR, FLOAT_ARRAY = 13, 18, 21, 22, 23


class Obj:
    """One object: a class ID and its fields in order, each (field ID, value)."""

    def __init__(self, cid: int, fields: list[tuple[int, object]]):
        self.cid = cid
        self.fields = fields

    def set(self, fid: int, value) -> "Obj":
        for i, (f, _) in enumerate(self.fields):
            if f == fid:
                self.fields[i] = (fid, value)
                return self
        raise KeyError(f"class {self.cid} has no field {fid}")


# Typed values. A bare Obj is written inline the first time and as a reference after that.
def byte(v: int): return (BYTE, v)
def i16(v: int): return (INT16, v)
def i32(v: int): return (INT32, v)
def boolean(v: bool): return (BOOL, bool(v))
def double(v: float): return (DOUBLE, float(v))
def string(v: str): return (STRING, v)
def color(r, g, b, a=1.0): return (COLOR, (r, g, b, a))
def uuid(v: str): return (UUID, str(_uuid.UUID(v)))
def floats(v: list[float]): return (FLOAT_ARRAY, list(v))
def raw(v: bytes): return (BYTE_ARRAY, bytes(v))
NULL_OBJECT = (NULL, None)


def integer(v: int):
    """The smallest integer type that holds v, as Bitwig writes small values."""
    if 0 <= v < 128:
        return byte(v)
    if -32768 <= v < 32768:
        return i16(v)
    return i32(v)


class _Writer:
    def __init__(self):
        self.out = bytearray()
        self.ids: dict[int, int] = {}
        self.count = 0

    def u8(self, v): self.out.append(v & 0xFF)
    def i16(self, v): self.out += struct.pack(">h", v)
    def i32(self, v): self.out += struct.pack(">i", v)
    def i64(self, v): self.out += struct.pack(">q", v)
    def f32(self, v): self.out += struct.pack(">f", v)
    def f64(self, v): self.out += struct.pack(">d", v)

    def text(self, s: str):
        if all(ord(c) < 128 for c in s):
            self.i32(len(s))
            self.out += s.encode("ascii")
        else:
            units = s.encode("utf-16-be")
            self.i32((len(units) // 2) | -0x80000000)
            self.out += units

    def obj(self, o: Obj):
        self.i32(o.cid)
        self.body(o)

    def body(self, o: Obj):
        if id(o) in self.ids:
            raise ValueError(f"object of class {o.cid} written twice")
        self.count += 1
        self.ids[id(o)] = self.count
        for fid, v in o.fields:
            self.i32(fid)
            self.value(v)
        self.i32(0)

    def value(self, v):
        if isinstance(v, Obj):
            if id(v) in self.ids:
                self.u8(REF)
                self.i32(self.ids[id(v)])
            else:
                self.u8(OBJECT)
                self.obj(v)
            return
        if isinstance(v, list):
            self.u8(OBJECT_LIST)
            for item in v:
                if not isinstance(item, Obj):
                    raise TypeError("an object list holds objects")
                if id(item) in self.ids:
                    self.i32(1)
                    self.i32(self.ids[id(item)])
                else:
                    self.obj(item)  # the class ID is the item's tag
            self.i32(3)
            return
        tag, x = v
        self.u8(tag)
        if tag == BYTE: self.u8(x)
        elif tag == INT16: self.i16(x)
        elif tag == INT32: self.i32(x)
        elif tag == BOOL: self.u8(1 if x else 0)
        elif tag == DOUBLE: self.f64(x)
        elif tag == STRING: self.text(x)
        elif tag == NULL: pass
        elif tag == UUID:
            n = _uuid.UUID(x).int
            self.i64(struct.unpack(">q", struct.pack(">Q", n >> 64))[0])
            self.i64(struct.unpack(">q", struct.pack(">Q", n & (2**64 - 1)))[0])
        elif tag == COLOR:
            for c in x: self.f32(c)
        elif tag == FLOAT_ARRAY:
            self.i32(len(x))
            for c in x: self.f32(c)
        elif tag == BYTE_ARRAY:
            self.i32(len(x))
            self.out += x
        else:
            raise ValueError(f"type tag {tag} not supported")


def _meta(fields: list[tuple[str, object]]) -> bytes:
    """The metadata object: class 4, named fields."""
    w = _Writer()
    w.i32(4)
    w.text("meta")
    for name, v in fields:
        w.i32(1)
        w.text(name)
        w.value(v)
    w.i32(0)
    return bytes(w.out)


def document(meta: list[tuple[str, object]], body: Obj, document_version: int) -> bytes:
    """A complete plain document (format 3, serialization 2)."""
    m = _meta(meta)
    w = _Writer()
    w.obj(body)
    offset = 42 + len(m) + 5001
    header = "BtWg%04x%04x%04x%08x%016x%02x" % (3, 2, document_version, offset, 0, 0)
    assert len(header) == 42
    return header.encode("ascii") + m + b" " * 5000 + b"\n" + bytes(w.out)
