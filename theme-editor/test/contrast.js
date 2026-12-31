/*
 * The picture's Contrast (package/editor/picture/contrast.js) against what Bitwig 6.1.10's own code makes of the same
 * colours: Midtones and Black level as its renderer drew them, the timeline, the darker part outside the loop and the beat
 * lines as its colour class worked them out. Run: node contrast.js. A difference of 1 (of 255) is rounding.
 */
"use strict";
const C = require("../package/editor/picture/contrast.js");
// colours as RRGGBBAA ("a over b": a drawn on b)
const colours = ["000000ff", "0f0f0fff", "1e1e1eff", "2d2d2dff", "3c3c3cff", "4b4b4bff", "5a5a5aff", "696969ff", "787878ff", "878787ff", "969696ff", "a5a5a5ff", "b4b4b4ff", "c3c3c3ff", "d2d2d2ff", "e1e1e1ff", "f0f0f0ff", "ffffffff", "a5cd68ff", "4d3c1aff", "ca264eff", "18b8ffff", "25165eff", "3031d0ff", "bb3b93ff", "1db208ff", "6decebff", "1332a1ff", "2c0146ff", "de06ceff", "a5cd6827 over 636363ff", "4d3c1aef over 636363ff", "ca264e7e over 636363ff", "18b8ff6c over 636363ff", "25165e0b over 636363ff", "3031d0f7 over 636363ff"];
// "midtones:black level": what Bitwig drew, in that order
const drawn = {
  "0:0": "000000 000000 050505 0f0f0f 1a1a1a 262626 333333 414141 505050 606060 707070 828282 949494 a8a8a8 bcbcbc d2d2d2 e8e8e8 ffffff 82b540 281a02 b10a29 019aff 090037 1112ba 9d196d 049200 45e2e0 00137d 0e0022 cd00b7 464e3c 281b05 742231 22638e 38383a 1213b6",
  "0:100": "0d0d0d 141414 1d1d1d 262626 303030 3b3b3b 474747 535353 616161 6f6f6f 7e7e7e 8e8e8e 9f9f9f b0b0b0 c3c3c3 d6d6d6 eaeaea ffffff 8ebc52 3c301a b9213d 19a3ff 21184a 2828c0 a72f7b 1c9c11 57e5e3 16298a 250d37 d210be 585f4f 3d321d 823745 387299 4b4b4d 2929bc",
  "0:50": "000000 080808 111111 1a1a1a 252525 313131 3d3d3d 4a4a4a 585858 676767 777777 888888 9a9a9a acacac bfbfbf d4d4d4 e9e9e9 ffffff 88b949 32250e b51633 0d9eff 150c40 1d1dbd a22474 109704 4ee3e2 0a1e83 1a012d d003ba 4f5645 332711 7c2e3c 2d6a93 434345 1e1eb9",
  "100:0": "000000 0a0a0a 212121 363636 4a4a4a 5e5e5e 707070 828282 939393 a2a2a2 b1b1b1 bfbfbf cccccc d8d8d8 e3e3e3 ededed f7f7f7 ffffff bfe081 604a1b dd2c62 18cfff 2b1575 3a3be2 d249ae 1fca00 86f4f4 103dbb 350057 eb00e0 858a7c 624d21 ab546e 519fb3 77767a 3c3ddf",
  "100:100": "0d0d0d 222222 363636 494949 5c5c5c 6d6d6d 7e7e7e 8e8e8e 9d9d9d ababab b9b9b9 c5c5c5 d1d1d1 dcdcdc e6e6e6 efefef f7f7f7 ffffff c5e38d 6f5c31 e14071 2ed4ff 3f2b82 4d4ee5 d65ab6 35cf18 92f5f5 274fc2 480e67 ed15e3 919689 715f37 b4657d 61a8ba 858488 4f50e2",
  "100:50": "000000 161616 2b2b2b 404040 535353 656565 777777 888888 989898 a7a7a7 b5b5b5 c2c2c2 cecece dadada e5e5e5 eeeeee f7f7f7 ffffff c2e187 685326 df3669 23d2ff 35207c 4345e3 d452b2 2acd0c 8cf5f4 1c46bf 3e015f ec09e2 8b8f82 69562c af5c75 59a3b6 7d7c80 4547e0",
  "25:50": "000000 0b0b0b 171717 242424 313131 3e3e3e 4b4b4b 5a5a5a 686868 777777 878787 969696 a7a7a7 b8b8b8 c9c9c9 dadada ececec ffffff 96c359 403114 c01e40 13abff 1d114f 2627c6 af3083 17a506 5de8e6 0f2892 230139 d705c4 5e6555 413318 89394a 38789c 515153 2728c2",
  "50:0": "000000 030303 131313 222222 323232 424242 525252 616161 717171 818181 919191 a1a1a1 b0b0b0 c0c0c0 d0d0d0 e0e0e0 efefef ffffff a1cb60 44320f c71b45 0cb4ff 1a0a56 2627ce b8318e 12ae00 66ebea 07289c 21003d dc00cc 666c5c 463514 903b50 3980a0 58575b 2829cb",
  "50:100": "0d0d0d 1b1b1b 292929 383838 464646 545454 626262 717171 7f7f7f 8d8d8d 9b9b9b aaaaaa b8b8b8 c6c6c6 d4d4d4 e3e3e3 f1f1f1 ffffff aad070 564625 cd3157 24bcff 302266 3a3bd2 be4598 28b614 74edec 1f3ca6 370e4f e012d0 747a6b 58492a 9b4e61 4c8da9 68676a 3b3cce",
  "50:25": "000000 090909 181818 282828 373737 474747 565656 656565 757575 848484 939393 a3a3a3 b2b2b2 c2c2c2 d1d1d1 e0e0e0 f0f0f0 ffffff a3cc64 493714 c9214a 12b6ff 20105a 2b2ccf b93690 17b002 69eceb 0d2d9f 270041 dd00cd 696f5f 4a3a19 934055 3e83a2 5b5b5e 2d2ecc",
  "50:50": "000000 0f0f0f 1e1e1e 2d2d2d 3c3c3c 4b4b4b 5a5a5a 696969 787878 878787 969696 a5a5a5 b4b4b4 c3c3c3 d2d2d2 e1e1e1 f0f0f0 ffffff a5cd68 4d3c1a ca264e 18b8ff 25165e 3031d0 bb3b93 1db208 6deceb 1332a1 2c0146 de06ce 6c7263 4e3e1e 964559 4387a5 605f62 3132cc",
  "50:75": "060606 151515 242424 323232 414141 505050 5e5e5e 6d6d6d 7b7b7b 8a8a8a 999999 a7a7a7 b6b6b6 c5c5c5 d3d3d3 e2e2e2 f0f0f0 ffffff a7ce6c 514120 cb2b52 1ebaff 2a1c62 3536d1 bd4096 23b40e 71ecec 1937a3 31074b df0ccf 717768 524324 98495d 488aa7 646366 3637cd",
  "63:41": "000000 0f0f0f 1f1f1f 303030 404040 505050 606060 707070 7f7f7f 8e8e8e 9d9d9d acacac bababa c8c8c8 d6d6d6 e4e4e4 f2f2f2 ffffff acd26f 52401b cf2854 19beff 271764 3334d5 c13f9a 1eb807 74eeed 1335a8 2f004b e105d3 73796a 544320 9b495f 488da9 676669 3435d1",
  "75:50": "000000 131313 252525 363636 474747 585858 696969 787878 888888 979797 a5a5a5 b4b4b4 c1c1c1 cecece dbdbdb e8e8e8 f4f4f4 ffffff b4d777 5a4720 d42e5c 1dc5ff 2d1b6d 3a3bda c746a3 23bf0a 7df0f0 173cb0 350153 e507d8 7c8172 5b4a25 a25066 4d94ad 6f6e72 3c3dd7",
};
// Grey 2, 3, 4, Timeline Background: the timeline, and what lies over it outside the loop (r,g,b,a, 0 to 255)
const timeline = `
262626 323232 3d3d3d 0 38,38,38,255 0,0,0,38
262626 323232 3d3d3d 10 40,40,40,255 0,0,0,38
262626 323232 3d3d3d 20 42,42,42,255 0,0,0,38
262626 323232 3d3d3d 30 45,45,45,255 0,0,0,38
262626 323232 3d3d3d 40 47,47,47,255 0,0,0,38
262626 323232 3d3d3d 50 50,50,50,255 0,0,0,38
262626 323232 3d3d3d 55 51,51,51,255 0,0,0,38
262626 323232 3d3d3d 60 52,52,52,255 0,0,0,38
262626 323232 3d3d3d 70 54,54,54,255 1,1,1,38
262626 323232 3d3d3d 80 56,56,56,255 2,2,2,38
262626 323232 3d3d3d 90 58,58,58,255 2,2,2,38
262626 323232 3d3d3d 100 61,61,61,255 4,4,4,38
1b2a3c 2c4460 5a7090 0 27,42,60,255 2,0,6,38
1b2a3c 2c4460 5a7090 10 30,47,67,255 2,0,7,38
1b2a3c 2c4460 5a7090 20 33,52,74,255 3,0,8,38
1b2a3c 2c4460 5a7090 30 37,57,81,255 3,0,13,38
1b2a3c 2c4460 5a7090 40 40,62,88,255 0,0,17,38
1b2a3c 2c4460 5a7090 50 44,68,96,255 0,0,23,38
1b2a3c 2c4460 5a7090 55 48,72,100,255 0,5,26,38
1b2a3c 2c4460 5a7090 60 53,76,105,255 0,9,30,38
1b2a3c 2c4460 5a7090 70 62,85,115,255 0,16,38,38
1b2a3c 2c4460 5a7090 80 71,94,124,255 0,23,45,38
1b2a3c 2c4460 5a7090 90 80,103,134,255 11,29,53,38
1b2a3c 2c4460 5a7090 100 90,112,144,255 19,36,61,38
e0d8c8 f0ead8 ffffff 0 224,216,200,255 129,122,108,38
e0d8c8 f0ead8 ffffff 10 227,219,203,255 132,125,111,38
e0d8c8 f0ead8 ffffff 20 230,223,206,255 134,128,114,38
e0d8c8 f0ead8 ffffff 30 233,226,209,255 137,131,116,38
e0d8c8 f0ead8 ffffff 40 236,230,212,255 140,134,119,38
e0d8c8 f0ead8 ffffff 50 240,234,216,255 143,138,122,38
e0d8c8 f0ead8 ffffff 55 241,236,219,255 144,140,125,38
e0d8c8 f0ead8 ffffff 60 243,238,223,255 146,141,128,38
e0d8c8 f0ead8 ffffff 70 246,242,231,255 148,145,135,38
e0d8c8 f0ead8 ffffff 80 249,246,239,255 151,148,142,38
e0d8c8 f0ead8 ffffff 90 252,250,247,255 154,152,149,38
e0d8c8 f0ead8 ffffff 100 255,255,255,255 156,156,156,38
300010 602040 00c0a0 0 48,0,16,255 4,0,0,38
300010 602040 00c0a0 10 57,6,25,255 5,0,0,38
300010 602040 00c0a0 20 67,12,35,255 5,0,0,38
300010 602040 00c0a0 30 76,19,44,255 5,0,0,38
300010 602040 00c0a0 40 86,25,54,255 7,0,0,38
300010 602040 00c0a0 50 96,32,64,255 15,0,5,38
300010 602040 00c0a0 55 86,48,73,255 14,0,10,38
300010 602040 00c0a0 60 76,64,83,255 12,3,16,38
300010 602040 00c0a0 70 57,96,102,255 0,25,30,38
300010 602040 00c0a0 80 38,128,121,255 0,48,44,38
300010 602040 00c0a0 90 19,160,140,255 0,73,59,38
300010 602040 00c0a0 100 0,192,160,255 0,100,75,38`;
// Beat Grid Lines, a line's weight: its strength on the timeline and over a clip (0 to 255)
const lines = `
0 1.0 0 0
0 0.85 0 0
0 0.45 0 0
10 1.0 25 20
10 0.85 21 17
10 0.45 11 9
25 1.0 63 50
25 0.85 53 43
25 0.45 28 22
50 1.0 127 102
50 0.85 107 86
50 0.45 57 45
75 1.0 191 102
75 0.85 162 86
75 0.45 85 45
100 1.0 255 102
100 0.85 216 86
100 0.45 114 45`;

const hex = (s) => [0, 2, 4].map((i) => parseInt(s.slice(i, i + 2), 16)).concat(s.length > 6 ? parseInt(s.slice(6), 16) / 255 : 1);
let n = 0, failed = 0, exact = 0;
const compare = (what, mine, theirs) => {
  n++;
  const off = Math.max(...mine.map((v, i) => Math.abs(Math.round(v) - theirs[i])));
  if (!off) exact++;
  if (off > 1) { failed++; console.log("FAIL", what, "here", mine.map(Math.round).join(), "Bitwig", theirs.join()); }
};
const full = (c) => [c[0], c[1], c[2], c[3] * 255], rows = (t) => t.trim().split("\n").map((l) => l.split(" "));
for (const [k, row] of Object.entries(drawn)) {
  const [midtones, black_level] = k.split(":").map(Number), got = row.split(" ");
  colours.forEach((c, i) => {
    const out = c.split(" over ").reverse().map((x) => C.shape(hex(x), { midtones, black_level })).reduce((under, c) => c.map((v, j) => (j === 3 ? 1 : under[j] * (1 - c[3]) + v * c[3])));
    compare(k + " " + c, out.slice(0, 3), hex(got[i]).slice(0, 3));
  });
}
for (const [a, b, c, t, lane, out] of rows(timeline)) {
  const got = C.timeline(hex(a), hex(b), hex(c), { timeline_background: Number(t) });
  compare("timeline " + [a, b, c, t].join(" "), full(got), lane.split(",").map(Number));
  compare("outside the loop " + [a, b, c, t].join(" "), full(C.outside(got)), out.split(",").map(Number));
}
for (const [g, w, line, over] of rows(lines)) {
  const set = { beat_grid_lines: Number(g), beat_grid_colour: "black" };
  compare("line " + g + " " + w, [C.line(Number(w), set)[3] * 255], [Number(line)]);
  compare("line over a clip " + g + " " + w, [C.clipLine(Number(w), set)[3] * 255], [Number(over)]);
}
console.log(n + " compared, " + exact + " the same, " + (n - exact - failed) + " off by 1, " + failed + " further off");
console.log(failed ? "CONTRAST_TEST_FAIL" : "CONTRAST_TEST_PASS");
process.exitCode = failed ? 1 : 0;
