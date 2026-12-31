#include "lib.h"
// Where each detune style really puts the copies (the peaks of a long spectrum of an 1760 Hz sine), their average, the level and
// how strongly the loudness repeats (Affliction's pulse). Then Planetary against its offsets and knob, and a hash of Original's output.
enum { N = 1 << 18, DEC = 16 };
static const char *SN[] = {"Original", "Planetary", "Affliction", "Oracle"};
static double cents[64]; static int found;
static void feed(U *u, double key, double *ph, int saw) { double f = kf(key) / 192000; for (int i = 0; i < 1024; i++) { *ph += f; *ph -= floor(*ph); u->in[2 * i] = u->in[2 * i + 1] = saw ? 2 * *ph - 1 : sin(2 * PI * *ph); } ufill(u->pit, 2048, (key - 60) / 120); }
static int up(const void *a, const void *b) { double d = *(double *)a - *(double *)b; return d < 0 ? -1 : d > 0; }
static void peaks(int style, int voices, double det) {
    static cx a[N]; U *u = unew(); u->style = style; u->voices = voices; ufill(u->det, BS, det); ufill(u->wid, BS, 0); double ph = 0, hz = 1760; long n = 0;
    for (int b = 0; n < N; b++) { feed(u, 93, &ph, 0); ublock(u); if (b > 400) for (int i = 0; i < 1024 && n < N; i += DEC, n++) { double w = .42 - .5 * cos(2 * PI * n / N) + .08 * cos(4 * PI * n / N); a[n].re = u->out[2 * i] * w; a[n].im = 0; } }
    ufree(u); fft(a, N); double bin = 192000. / DEC / N, best[64]; int lo = hz * .85 / bin, hi = hz * 1.15 / bin; found = 0;
    static double m[N]; for (int k = lo - 1; k <= hi + 1; k++) m[k] = 10 * log10(a[k].re * a[k].re + a[k].im * a[k].im + 1e-30);
    double top = -999; for (int k = lo; k <= hi; k++) top = fmax(top, m[k]);
    for (int k = lo; k <= hi; k++) if (m[k] > m[k - 1] && m[k] >= m[k + 1] && m[k] > top - 12 && found < 64) { double d = .5 * (m[k - 1] - m[k + 1]) / (m[k - 1] - 2 * m[k] + m[k + 1]); cents[found++] = 1200 * log2((k + d) * bin / hz); }
    qsort(cents, found, 8, up);
}
static void level(int style) {   // a saw at 110 Hz, 20 s: mean level against the input, and the loudness curve's strongest repeat
    U *u = unew(); u->style = style; ufill(u->det, BS, .3); ufill(u->wid, BS, 0); double ph = 0, e = 0, d = 0, pk = 0; static double env[4000]; int n = 0;
    for (int b = 0; b < 4000; b++) { feed(u, 45, &ph, 1); ublock(u); double s = 0; for (int i = 0; i < 1024; i++) { s += u->out[2 * i] * u->out[2 * i]; d += u->in[2 * i] * u->in[2 * i]; pk = fmax(pk, fabs(u->out[2 * i])); } e += s; env[n++] = s; }
    ufree(u); double m = 0, v = 0, r = 0; int at = 0; for (int i = 200; i < n; i++) m += env[i] / (n - 200); for (int i = 200; i < n; i++) v += (env[i] - m) * (env[i] - m);
    for (int l = 60; l < 1800; l++) { double s = 0, p = 0; for (int i = 200; i + l < n; i++) s += (env[i] - m) * (env[i + l] - m), p++; s = s / p / (v / (n - 200)); if (s > r) r = s, at = l; }
    printf("   level %+.1f dB, peak %.2f, loudness repeats %.0f %% (after %.2f s)\n", 10 * log10(e / d), pk, 100 * r, at * 1024 / 192000.);
}
// Oracle. With 2 voices and full Width each side is one copy, so a sine's phase shows its pitch from moment to moment. With more
// voices the energy-weighted frequency of the sum is the copies' average; the detector's own offset, read from Voices 1, is taken off. Then: does a note repeat, and do notes differ?
static void oracle(void) {
    enum { SEC = 120, RATE = 10 }; static double p[2][SEC * RATE]; const double hz = 1760;
    for (int d = 0; d < 3; d++) {
        double det = d == 0 ? 0 : d == 1 ? .15 : .5; U *u = unew(); u->style = 3; u->voices = 2; u->playing = 1; ufill(u->det, BS, det); ufill(u->wid, BS, 1); double ph = 0, re[2] = {0}, im[2] = {0}, last[2] = {0}, turn[2] = {0}; long n = 0; int k = 0;
        for (long b = 0; k < SEC * RATE; b++) { feed(u, 93, &ph, 0); ublock(u); for (int i = 0; i < 1024 && k < SEC * RATE; i++) { double a = 2 * PI * fmod(hz / 192000 * n, 1); n++; for (int c = 0; c < 2; c++) re[c] += u->out[2 * i + c] * cos(a), im[c] -= u->out[2 * i + c] * sin(a);
            if (n % 960 == 0) for (int c = 0; c < 2; c++) { double f = atan2(im[c], re[c]), g = f - last[c]; last[c] = f; turn[c] += g - 2 * PI * floor(g / (2 * PI) + .5); re[c] = im[c] = 0; }
            if (n % (192000 / RATE) == 0) { for (int c = 0; c < 2; c++) p[c][k] = 1200 * log2(1 + turn[c] / (2 * PI) * RATE / hz), turn[c] = 0; k++; } } }
        ufree(u); printf("Oracle, 2 voices, %2.0f ct:", det * 100);
        for (int c = 0; c < 2; c++) { double m = 0, v = 0, lo = 1e9, hi = -1e9, sp = 0, r = 0; int at = 0, N2 = SEC * RATE - 10; double *q = p[c] + 10; for (int i = 0; i < N2; i++) m += q[i] / N2, lo = fmin(lo, q[i]), hi = fmax(hi, q[i]); for (int i = 0; i < N2; i++) v += (q[i] - m) * (q[i] - m) / N2; for (int i = 1; i < N2; i++) sp = fmax(sp, fabs(q[i] - q[i - 1]) * RATE);
            for (int l = 60; l < N2 / 2; l++) { double s = 0; for (int i = 0; i + l < N2; i++) s += (q[i] - m) * (q[i + l] - m) / (N2 - l); if (s / v > r) r = s / v, at = l; }
            printf("  %s mean %+.2f, wander rms %.2f, %+.1f to %+.1f, fastest %.2f ct/s, strongest repeat %.0f %% (%.0f s)", c ? "| right" : "left", m, sqrt(v), lo, hi, sp, 100 * r, at / (double)RATE); }
        puts("");
    }
    static const int V[] = {2, 3, 4, 7, 8, 16};
    for (int v = 0; v < 6; v++) { printf("Oracle, %2d voices, 50 ct: average of all copies over 4 minutes, four notes:", V[v]); double own = 0; for (int q = -1; q < 4; q++) { U *u = unew(); u->style = 3; ufill(u->wid, BS, 0); for (int i = 0; i < BS; i++) u->beats[i] = q; u->voices = q < 0 ? 1 : V[v]; u->playing = 1; ufill(u->det, BS, .5); double ph = 0, zr = 0, zi = 0, num = 0, den = 0; long n = 0; for (int b = 0; b < 45000; b++) { feed(u, 93, &ph, 0); ublock(u); double re = 0, im = 0; for (int i = 0; i < 1024; i++) { double a = 2 * PI * fmod(hz / 192000 * n, 1); n++; re += u->out[2 * i] * cos(a); im -= u->out[2 * i] * sin(a); if (i % 64 == 63) { if (b > 100) { num += zr * im - zi * re; den += zr * re + zi * im; } zr = re; zi = im; re = im = 0; } } }
        ufree(u); double got = 1200 * log2(1 + atan2(num, den) / (2 * PI) * 192000 / 64 / hz); if (q < 0) own = got; else printf(" %+.2f", got - own); } puts(" ct"); }
    float *A = malloc(400 * 8192); int same[5] = {0};
    for (int t = 0; t < 5; t++) { U *u = unew(); u->style = 3; u->playing = t < 3; for (int again = 0; again < (t > 2 ? t - 1 : 1); again++) { if (again) { __NCunison_start(u->self, 0); for (int e = 0; e < 5; e++) u->last[e] = -1; } double ph = 0; for (int i = 0; i < 512 / 2; i++) u->beats[i] = t == 2 ? 5 : 4 - .004 * (t == 1); same[t] = 0; for (int b = 0; b < 400; b++) { feed(u, 60, &ph, 1); ufill(u->det, BS, .15); ufill(u->wid, BS, 1); ublock(u); if (t == 0 || (t == 3 && again == 1)) memcpy((char *)A + b * 8192, u->out, 8192); else same[t] += !memcmp((char *)A + b * 8192, u->out, 8192); } } ufree(u); }
    printf("Oracle, the same note in a new instance, its block starting 0.004 beat earlier: %d of 400 blocks the same. One beat later: %d. Song stopped, third against second note: %d\n", same[1], same[2], same[4]); free(A);
}
int main(void) {
static const int V[] = {2, 4, 7, 8, 16};
    for (int s = 0; s < 4; s++) for (int v = 0; v < 5; v++) { peaks(s, V[v], 1); double m = 0; printf("%-9s%2d voices, 100 ct:", SN[s], V[v]); for (int i = 0; i < found; i++) printf(" %.1f", cents[i]), m += cents[i] / found; printf("  mean %+.1f%s\n", m, found == V[v] ? "" : "  (not all apart)"); if (V[v] == 7) level(s); }
    oracle();
    static const double O[] = {-.11002313, -.06288439, -.01952356, 0, .01991221, .06216538, .10745242}, K[][2] = {{39, .0591273}, {63, .0967273}, {95, .243418}, {119, .3928}, {127, 1}}; double worst = 0;
    for (int k = 0; k < 5; k++) { peaks(1, 7, K[k][0] / 127); printf("Planetary, knob %3.0f of 127, %d found:", K[k][0], found); for (int i = 0; i < 7 && found == 7; i++) { double w = 1200 * log2(1 + O[i] * K[k][1]); printf(" %.2f (%.2f)", cents[i], w); worst = fmax(worst, fabs(cents[i] - w)); } if (found != 7) worst = 99; puts(""); }
    printf("%s: largest error against its offsets and knob %.3f ct\n", worst < .1 ? "PLANETARY_OK" : "PLANETARY_FAIL", worst);
    uint64_t h = 14695981039346656037ull; uint32_t R = 5;
    for (int c = 0; c < 24; c++) { U *u = unew(); u->mode = c / 12; u->cycles = 1 + c % 3; double ph = 0, key = 24 + 5 * c; u->voices = 1 + (c * 7) % 16; for (int b = 0; b < 600; b++) { R = R * 1664525 + 1013904223; if (b % 50 == 49) u->voices = 1 + (R >> 20) % 16; if (c % 4 == 3) key += .02; feed(u, key, &ph, 1); ufill(u->det, BS, .05 * (1 + b / 100)); ufill(u->wid, BS, c % 2); ublock(u); for (int i = 0; i < 2048; i++) { uint32_t x; memcpy(&x, u->out + i, 4); h = (h ^ x) * 1099511628211ull; } } ufree(u); }
    printf("Original's output: %016llx\n", (unsigned long long)h); return 0;
}
