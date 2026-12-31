"""Declarations of the Grid module objects we use, by Bitwig's schema class and field IDs.

Each function returns a new object declared by us. Comments name the schema class; field comments
name the field. Panel units are Grid cells.
"""
from __future__ import annotations

from pathlib import Path

from .ramona import (NULL_OBJECT, Obj, boolean, byte, color, double, floats, i16, i32, integer, raw, string,
                     uuid)

GREY = color(.5, .5, .5, 1.0)


# --- Components -------------------------------------------------------------------------------

def settings(connections: list[Obj], polyphonic: bool) -> Obj:
    """component_settings (236): inport connections and polyphony."""
    desktop = Obj(17, [(17, byte(0)), (18, byte(0)), (19, GREY)])
    return Obj(236, [(612, desktop), (614, connections), (615, boolean(polyphonic))])


def conn(source: Obj, outport: int = 0, unconnected: float = 0.0) -> Obj:
    """inport_connection (105): source component, its outport index, value when unconnected."""
    return Obj(105, [(248, source), (249, integer(outport)), (6443, double(unconnected))])


def unconnected() -> Obj:
    """inport_connection (105) with no source: the inport takes its own value."""
    return Obj(105, [(248, NULL_OBJECT), (249, byte(0)), (6443, double(0.0))])


# Port colours as Bitwig numbers its signal colours.
PITCH_COLOR, GATE_COLOR, VELOCITY_COLOR, PHASE_COLOR, AUDIO_COLOR, ANY_COLOR = 1, 2, 4, 5, 8, 998


def inport(pid: str, name: str, color_=ANY_COLOR, channels=0, default=0.0, colorize=False) -> Obj:
    """Module input port (2002)."""
    return Obj(2002, [(6194, settings([], True)), (607, byte(channels)), (608, byte(0)), (10378, i16(color_) if color_ > 127 else byte(color_)),
                      (7123, string(name)), (7124, string(pid)), (7234, double(default)), (10380, boolean(colorize))])


def outport(pid: str, name: str, connection: Obj, color_=ANY_COLOR, channels=0) -> Obj:
    """Module output port (2000), fed by one connection."""
    return Obj(2000, [(6194, settings([connection], True)), (607, byte(channels)), (608, byte(0)), (10378, i16(color_) if color_ > 127 else byte(color_)),
                      (3639, string(name)), (3640, string(pid))])


# Nitro port kinds.
AUDIO, EVENT, VALUE = 1, 2, 3


def audio(name: str, channels: int = 8): return (name, AUDIO, channels, 0, "")
def value_i32(name: str): return (name, VALUE, 0, 4, "i32")
def value_bool(name: str): return (name, VALUE, 0, 1, "i1")
def value_floats(name: str, n: int): return (name, VALUE, 0, 4 * n, "[ %d x float ]" % n)
def value_f32(name: str): return (name, VALUE, 0, 4, "float")
def event_f32(name: str): return (name, EVENT, 0, 4, "float")
def event_void(name: str): return (name, EVENT, 0, 0, "void")
def event_floats(name: str, n: int): return (name, EVENT, 0, 4 * n, "[ %d x float ]" % n)


def _port_info(index: int, is_input: bool, port) -> Obj:
    """nitro_port_info (2428): one declared port of a Nitro program."""
    name, kind, channels, size, typ = port
    return Obj(2428, [(8557, string(name)), (8558, string("")), (8559, byte(channels)), (8560, integer(index)), (8561, byte(kind)),
                      (8562, boolean(is_input)), (10071, boolean(False)), (8563, i32(16777215)), (8564, boolean(False)),
                      (8565, integer(size)), (8566, string(typ))])


def nitro(source, connections: list[Obj], inputs: list, outputs: list, polyphonic: bool) -> Obj:
    """nitro_atom (1721) holding our program as source text (storage version 0 + text): a file, or text."""
    code = (source.read_bytes() if isinstance(source, Path) else source.encode("utf-8")).replace(b"\r\n", b"\n")
    return Obj(1721, [(6194, settings(connections, polyphonic)), (607, byte(0)), (608, byte(0)), (11357, string("")),
                      (10421, raw(b"\0" + code)), (14616, boolean(False)), (11360, boolean(False)), (6567, byte(0)), (9972, []),
                      (15756, [_port_info(i, True, p) for i, p in enumerate(inputs)]),
                      (15757, [_port_info(i, False, p) for i, p in enumerate(outputs)])])


def _parameter(cid: int, pid: str, name: str, short: str, value_type: Obj, value_field: int, value, polyphonic: bool,
               automate: bool) -> Obj:
    return Obj(cid, [(6194, settings([unconnected()], polyphonic)), (607, byte(0)), (608, byte(0)), (701, string(pid)), (374, string(name)),
                     (821, string(short)), (10561, boolean(False)), (3826, string("")), (702, value_type),
                     (7489, boolean(automate)), (7490, boolean(automate)), (value_field, value)])


def int_parameter(pid: str, name: str, short: str, lo: int, hi: int, default: int, polyphonic=False, automate=True,
                  origin=0, prefix="") -> Obj:
    """integer_value_atom (394) with integer_value_type (143)."""
    vt = Obj(143, [(16666, boolean(False)), (345, integer(lo)), (346, integer(hi)), (6956, integer(default)), (819, string(prefix)),
                   (820, string("")), (4723, integer(origin)), (4724, double(-1))])
    return _parameter(394, pid, name, short, vt, 828, integer(default), polyphonic, automate)


def bool_parameter(pid: str, name: str, short: str, default: bool, automate=True) -> Obj:
    """boolean_value_atom (87) with boolean_value_type (198)."""
    vt = Obj(198, [(4755, string("")), (6957, boolean(default))])
    return _parameter(87, pid, name, short, vt, 210, boolean(default), False, automate)


def trigger_parameter(pid: str, name: str, short: str) -> Obj:
    """trigger_atom (239): a button's press, sent as an event."""
    return Obj(239, [(6194, settings([], False)), (607, byte(0)), (608, byte(0)), (701, string(pid)), (374, string(name)), (821, string(short)),
                     (10561, boolean(False))])


def data_array(pid: str, values: list[float]) -> Obj:
    """data_array_component (1870): an array of floats saved with the module. Over 4096 floats the audio engine stops when
    the file is added (8208 did, 4104 didn't), and Nitro Devices refuses the file: warned here."""
    if len(values) > 4096:
        import sys
        print(f"WARNING: data array {pid} holds {len(values)} floats, more than 4096: Nitro Devices will refuse this file", file=sys.stderr)
    return Obj(1870, [(6194, settings([], False)), (6614, string(pid)), (6609, floats(values)), (6613, integer(len(values)))])


def observer(source: Obj, outport: int, pid: str = "") -> Obj:
    """polyphonic_observer_atom (1815): lets a display read one value of each voice."""
    return Obj(1815, [(6194, settings([conn(source, outport)], True)), (607, byte(0)), (608, byte(0)), (6533, byte(1)), (10303, string(pid))])


def device_input(source_id: str, amount: Obj) -> Obj:
    """device_input_proxy_atom (3300): a signal of the Grid device, such as its phase, switched by a parameter."""
    return Obj(3300, [(6194, settings([], True)), (607, byte(0)), (608, byte(0)), (9794, string(source_id)), (10295, boolean(False)),
                      (13501, boolean(False)), (10555, amount)])


def transport() -> Obj:
    """transport_component (1839): whether the transport plays."""
    return Obj(1839, [(6194, settings([], False)), (10070, boolean(False))])


# --- Panels -----------------------------------------------------------------------------------

def _item(cid: int, layout, fields: list, tooltip="", help_id="") -> Obj:
    return Obj(cid, [(6226, layout), (6309, boolean(True)), (6310, boolean(True)), (6867, string(tooltip)), (10543, string(help_id)),
                     (10546, byte(0))] + fields)


def at(x: int, y: int, w: int, h: int) -> Obj:
    """grid_panel_item_layout_settings (1694): a place in a grid group."""
    return Obj(1694, [(6217, byte(w)), (6218, byte(h)), (6215, byte(x)), (6216, byte(y))])


def size(w: int, h: int, expand_w=False, expand_h=False) -> Obj:
    """box_panel_item_layout_settings (1695): a size in a box, optionally taking the free space."""
    return Obj(1695, [(6217, byte(w)), (6218, byte(h)), (7552, boolean(expand_w)), (7553, boolean(expand_h))])


def fill() -> Obj:
    """Layout settings (1803) of an item that fills its display."""
    return Obj(1803, [(6217, byte(1)), (6218, byte(1))])


# Panel item classes, for naming an item in an error.
_ITEM_NAMES = {1679: "box", 1681: "group", 1683: "label", 1686: "gap", 1702: "toggle", 1713: "number field",
               1719: "image", 1726: "popup", 1802: "stack", 1804: "display", 1880: "trigger", 2001: "port",
               3405: "button"}


def _describe(item: Obj) -> str:
    """An item as an error names it: its kind, and its text, help ID or tooltip if it has one."""
    kind = _ITEM_NAMES.get(item.cid, f"panel item (class {item.cid})")
    for fid in (6219, 10543, 6867):   # text, help ID, tooltip
        for f, value in item.fields:
            if f == fid and isinstance(value, tuple) and isinstance(value[-1], str) and value[-1]:
                return f"{kind} '{value[-1]}'"
    for f, value in item.fields:   # 6221: a container's children; named by its first
        if f == 6221 and value and isinstance(value[0], Obj):
            return f"{kind} holding {_describe(value[0])}"
    return kind


def _check_children(items: list[Obj]) -> None:
    """Refuses a container child with no layout. Bitwig lays out a group's or box's children by reading each one's layout
    with no null check, so a file with such a child closes Bitwig when its panel is built, also for the browser's preview
    of a search result."""
    for child in items:
        if not isinstance(child, Obj):
            continue
        for fid, value in child.fields:
            if fid == 6226 and value == NULL_OBJECT:   # 6226: the item's layout
                raise ValueError(f"{_describe(child)} has no layout: a child of a group or box needs one "
                                 "(at() in a group, size() in a box)")


def _container(items: list[Obj], border: int, brightness: int, gradient: bool, title_color: int = 6) -> list:
    _check_children(items)
    return [(6221, items), (10681, string("")), (6228, byte(border)), (10212, byte(0)), (10213, boolean(gradient)),
            (10214, boolean(gradient)), (6242, string("")), (6243, boolean(False)),
            (6522, i16(title_color) if title_color > 127 else byte(title_color)), (6245, byte(brightness))]


def group(items: list[Obj], layout=NULL_OBJECT, border=0, brightness=1) -> Obj:
    """grid_panel_item (1681): children placed with at()."""
    return _item(1681, layout, _container(items, border, brightness, False))


def panel_item(kind: str, layout: Obj, **settings: str) -> Obj:
    """A panel item of Framework: Nitro Devices: an empty grid_panel_item (1681) whose help ID is
    'nitro.item:<kind> key=value ...'. The framework's hook on Bitwig's panel factory builds the item of that kind in its
    place, bound by name to this file's parameters and arrays. Without the framework it is an empty area."""
    help_id = "nitro.item:" + kind + "".join(f" {k}={v}" for k, v in settings.items())
    return _item(1681, layout, _container([], 0, 1, False), help_id=help_id)


def box(items: list[Obj], layout=NULL_OBJECT, horizontal=True, border=0, brightness=1, gap=False, title_color=6) -> Obj:
    """box_panel_item (1679): children in a row or column, sized with size()."""
    return _item(1679, layout, _container(items, border, brightness, False, title_color)
                 + [(6209, boolean(horizontal)), (9821, boolean(gap)), (6210, byte(1)), (6225, byte(0))])


def gap(layout: Obj) -> Obj:
    """gap_panel_item (1686): empty space."""
    return _item(1686, layout, [])


def port_widget(port: Obj, layout: Obj, tooltip="") -> Obj:
    """port_panel_item (2001)."""
    return _item(2001, layout, [(6220, port), (11012, byte(255)), (6241, string("")), (10547, NULL_OBJECT)], tooltip)


def number(parameter: Obj, layout: Obj, style=0, tooltip="", color_=998, align=2) -> Obj:
    """number_field_panel_item (1713)."""
    return _item(1713, layout, [(6220, parameter), (11012, byte(255)), (6540, byte(style)), (6581, boolean(True)),
                                (7526, i16(color_) if color_ > 127 else byte(color_)), (10029, byte(align)), (10034, string("")),
                                (10142, boolean(False)), (10294, boolean(False))], tooltip)


def toggle(parameter: Obj, layout: Obj, title: str, icon: str, style: int, label_style: int, color_: int, tooltip="") -> Obj:
    """toggle_button_panel_item (1702). The icon is one of Bitwig's own by name."""
    return _item(1702, layout, [(6220, parameter), (11012, byte(255)), (6241, string(title)), (6239, string(icon)), (6240, byte(style)),
                                (6267, byte(label_style)), (6552, boolean(False)), (6719, boolean(False)),
                                (7527, i16(color_) if color_ > 127 else byte(color_)), (7530, byte(0))], tooltip)


def trigger(atom: Obj, layout: Obj, title: str, tooltip="") -> Obj:
    """trigger_panel_item (1880): Bitwig's push button for a trigger parameter."""
    return _item(1880, layout, [(6220, atom), (11012, byte(255)), (6241, string(title)), (6694, byte(0))], tooltip)


def image(name: str, layout: Obj, scale=1.0, opacity=1.0, color_=8) -> Obj:
    """image_panel_item (1719), one of Bitwig's own icons by name."""
    return _item(1719, layout, [(6400, byte(1)), (6401, byte(1)), (6258, string(name)), (6259, string("")), (6521, byte(color_)),
                                (6767, double(scale)), (6768, double(opacity))])


def label(text: str, layout: Obj, h_align=1, v_align=1, color_=8, font=0) -> Obj:
    """label_panel_item (1683)."""
    return _item(1683, layout, [(6400, byte(h_align)), (6401, byte(v_align)), (6219, string(text)), (6520, byte(color_)),
                                (7188, byte(font)), (10780, boolean(False))])


def popup(panel_: Obj, layout: Obj, tooltip: str) -> Obj:
    """popup_panel_button_panel_item (1726): opens another panel, here the pop-out editor."""
    return _item(1726, layout, [(6270, panel_)], tooltip)


def display(items: list[Obj], layout: Obj, y_min: float, y_max: float, y_unit=1) -> Obj:
    """display_panel_item (1804): a drawing area for display items."""
    return _item(1804, layout, _container(items, 0, 0, True) + [
        (6504, double(0)), (6505, double(1)), (6506, byte(0)), (6507, byte(1)), (6508, double(y_min)), (6509, double(y_max)),
        (6510, byte(0)), (6511, byte(y_unit)), (6737, boolean(False)), (10289, boolean(False)), (10290, boolean(False)),
        (10291, boolean(True)), (10292, boolean(True)), (14223, boolean(False)), (13958, boolean(False)), (13965, boolean(False)),
        (13966, boolean(False)), (13967, boolean(False))])


def axes(show_x=False, show_y=True, y_label=True) -> Obj:
    """display_axes_panel_item (1805)."""
    return _item(1805, fill(), [(6888, boolean(show_x)), (6889, boolean(show_y)), (6890, boolean(True)), (6891, boolean(True)),
                                (6516, boolean(True)), (6517, boolean(y_label)), (6714, boolean(False))])


# Array display classes: a step row drawn and edited by Bitwig.
PITCH_ROW, BOOL_ROW, ACCENT_ROW, BAR_ROW = 3436, 3435, 5366, 1872


def step_row(cls: int, array: Obj, highlight: Obj, interactive=True, connect=False, highlight_color=6, tooltip="") -> Obj:
    """A data array display item: its row of steps and a highlight on the step an observer reports."""
    return _item(cls, fill(), [(6499, boolean(interactive)), (11117, boolean(False)), (6518, i16(998)), (10779, string("")),
                               (10888, string("")), (6615, array), (6616, boolean(True)), (6617, highlight),
                               (6618, byte(highlight_color)), (6620, byte(0)), (6621, byte(0)), (15999, i16(1024)),
                               (11111, boolean(False)), (16000, boolean(connect))], tooltip)


def expression(text: str, item: Obj, attribute: int) -> Obj:
    """panel_expression (1728): an attribute of a panel item computed from parameters and ports."""
    return Obj(1728, [(6274, string(text)), (6275, item), (6316, i16(attribute))])


# Attributes expressions drive.
VISIBLE, ENABLED, STEP_COUNT, Y_MIN, Y_MAX, VALUE_TEXT, TITLE, TEXT = 6309, 6310, 6620, 6508, 6509, 10034, 6242, 6219


def panel(name: str, root: Obj, w: int, h: int, expressions=(), resizable=False) -> Obj:
    """panel (1680)."""
    return _item(1680, NULL_OBJECT, [(6211, string(name)), (6212, root), (6232, byte(w)), (6233, byte(h)), (10404, boolean(resizable)),
                                     (10405, boolean(resizable)), (6277, list(expressions))])


def module(uid: str, name: str, category: str, description: str, creator: str, children: list[Obj], panels: list[Obj],
           inspector=NULL_OBJECT, accent_color=1, sort_order=0) -> Obj:
    """generic_module (1904): the module's identity, components in wiring order and panels."""
    return Obj(1904, [(6194, NULL_OBJECT), (173, children), (6213, panels), (177, []), (178, []), (6566, byte(0)), (11047, byte(11)),
                      (11110, byte(1)), (6834, NULL_OBJECT), (9820, inspector), (13647, byte(1)), (6369, uuid(uid)),
                      (6370, string(name)), (6371, string(description)), (6372, string(creator)), (6373, string("")),
                      (6374, string("")), (6375, string(category)), (6376, boolean(True)), (6695, NULL_OBJECT),
                      (9796, byte(accent_color)), (10243, integer(sort_order)), (11465, NULL_OBJECT)])


# The release a file is written for: its revision as Bitwig reports it.
RELEASES = {"6.0": ("a4423db0d9636f7cc91b87fdad9d8a40cc068943", 169140)}


def metadata(uid: str, name: str, category: str, description: str, creator: str, app_version: str) -> list:
    """The document's metadata fields, naming the Bitwig release the file is written for."""
    rev_id, rev_no = RELEASES[app_version]
    return [("application_version_name", string(app_version)), ("branch", string("releases")), ("comment", string("")),
            ("creator", string(creator)), ("device_category", string(category)), ("device_description", string(description)),
            ("device_id", string("module:" + uid)), ("device_name", string(name)), ("device_uuid", uuid(uid)),
            ("revision_id", string(rev_id)), ("revision_no", i32(rev_no)), ("sort_order", byte(0)), ("tags", string("")),
            ("type", string("application/bitwig-module"))]


# --- Self-contained editing: parameters Nitro can set, scripts, handles, shaders -------------

def decimal_parameter(pid: str, name: str, short: str, lo: float, hi: float, default: float, automate=False) -> Obj:
    """decimal_value_atom (289): a decimal parameter, set by the panel's scripts and drags. Hidden from automation and
    modulation unless automate."""
    vt = Obj(123, [(292, double(lo)), (293, double(hi)), (891, double(default)), (294, byte(0)), (295, byte(0)), (3014, byte(0)),
                   (1988, double(-1)), (296, byte(0)), (4433, boolean(False)), (4434, boolean(False))])
    return Obj(289, [(6194, settings([unconnected()], False)), (607, byte(0)), (608, byte(0)), (701, string(pid)), (374, string(name)),
                     (821, string(short)), (10561, boolean(False)), (3826, string("")), (702, vt), (712, double(default)),
                     (7489, boolean(automate)), (7490, boolean(automate))])


def button(text: str, layout, click: str, tooltip: str) -> Obj:
    """A push button made of Bitwig's items: a clickable (its click runs a panel script) holding a filled box with a
    label, so a press is one undo step and nothing in the engine is involved."""
    face = box([label(text, size(1, 1, True, True), h_align=1)], stacked(), border=1, brightness=4, gap=False)
    return _item(3405, layout, _container([face], 0, 1, False) + [(10185, string(click)), (11122, string(tooltip)),
                                                                  (10186, string("")), (11123, string(""))], tooltip)


def stacked() -> Obj:
    """stack_panel_item_layout_settings (1803): a stack child that fills the stack."""
    return Obj(1803, [(6217, byte(1)), (6218, byte(1))])


def stack(items: list[Obj], layout) -> Obj:
    """stack_panel_item (1802): children drawn on top of each other, later ones above."""
    return _item(1802, layout, _container(items, 0, 1, False))


def clickable(layout, click: str, click_desc: str, tooltip="") -> Obj:
    """clickable_container_panel_item (3405): an invisible area whose click (on release) runs a panel script. It holds
    one empty gap so that it takes the size its layout gives it (an empty container's largest size is nothing)."""
    return _item(3405, layout, _container([gap(stacked())], 0, 1, False) + [(10185, string(click)), (11122, string(click_desc)),
                                                              (10186, string("")), (11123, string(""))], tooltip)


def plot(items: list[Obj], layout) -> Obj:
    """display_panel_item (1804) whose plot fills the item (no margins, no axes): x and y in our own units, set by
    expressions on X_MAX, Y_MIN and Y_MAX."""
    return _item(1804, layout, _container(items, 0, 0, False) + [
        (6504, double(0)), (6505, double(16)), (6506, byte(0)), (6507, byte(0)), (6508, double(-12.5)), (6509, double(12.5)),
        (6510, byte(0)), (6511, byte(0)), (6737, boolean(False)), (10289, boolean(False)), (10290, boolean(False)),
        (10291, boolean(False)), (10292, boolean(False)), (14223, boolean(False)), (13958, boolean(False)), (13965, boolean(False)),
        (13966, boolean(False)), (13967, boolean(False))])


def _interactive(press="", release="", color_=998, limit=True) -> list:
    return [(6499, boolean(True)), (11117, boolean(limit)), (6518, i16(color_) if color_ > 127 else byte(color_)),
            (10779, string(press)), (10888, string(release))]


def point(x: Obj | None, y: Obj | None, offset_x=0.0, offset_y=0.0, gain_x=1.0, gain_y=1.0, press="", release="", label_="",
          square=False, color_=998, tooltip="") -> Obj:
    """display_point_panel_item (1806): a handle Bitwig drags in x and y, moving the parameters x and y. A missing
    parameter leaves that direction fixed at its offset (which an expression can drive). Bitwig places a point at
    value * gain + offset for a decimal parameter, and at its normalised value (0..1 over its range) * gain + offset for
    an integer one. press and release are single-expression panel scripts run inside the drag's undo step."""
    return _item(1806, stacked(), _interactive(press=press, release=release, color_=color_) + [
        (6496, string(label_)), (6500, double(offset_x)), (6501, double(offset_y)), (6512, x if x is not None else NULL_OBJECT),
        (6513, y if y is not None else NULL_OBJECT), (6730, boolean(False)), (6893, byte(1)), (6894, double(0)),
        (6991, double(gain_x)), (6992, double(gain_y)), (13594, byte(1 if square else 0))], tooltip)


def voice_lines(observer_: Obj, color_=6) -> Obj:
    """display_polyphonic_observer_panel_item (1816): a vertical line at each voice's x."""
    return _item(1816, stacked(), [(6499, boolean(False)), (11117, boolean(True)), (6518, byte(color_)), (10779, string("")),
                                   (10888, string("")), (6496, string("")), (6513, observer_), (6553, byte(0)), (6554, byte(0)),
                                   (6555, byte(0)), (6715, boolean(False)), (11095, boolean(False)), (6895, boolean(True)),
                                   (6896, boolean(False)), (6897, double(0)), (12365, boolean(False)), (12377, boolean(False)),
                                   (12378, i16(3000))])


def shader_atom(pid: str, code: str, sources: list[Obj]) -> Obj:
    """liliaceae_atom (5512): SkSL code that Bitwig's native visualizer draws. Its nine inputs: In Low, In Medium, In High
    (uniforms audioLow, audioMedium, audioHigh, four lanes each), Control 0-3, Note Gate, Note CV."""
    conns = list(sources) + [unconnected() for _ in range(9 - len(sources))]
    return Obj(5512, [(6194, settings(conns, False)), (607, byte(0)), (374, string("")), (11002, boolean(False)),
                      (701, string(pid)), (16316, string(code))])


def shader_view(atom: Obj, layout) -> Obj:
    """liliaceae_display_panel_item (5517): shows a shader atom. It takes no mouse input."""
    return _item(5517, layout, [(6220, atom)])


# More attributes expressions drive.
X_MAX, OFFSET_X, OFFSET_Y = 6505, 6500, 6501
