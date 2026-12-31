#include "lib.h"
#include "ref.h"
// The comparison file: each part twice, first true detuned oscillators, then Unison on one oscillator. One voice, an
// unfiltered saw, same spread, same start phases, one gain for the whole file.
enum { FS = 192000, MAXN = 75 * FS };
static float *mix; static long len; static FILE *list;
typedef struct { const char *name; double secs; int kind; } Part;
static const Part PARTS[] = {{"Short bass notes, 7 voices, 15 ct", 5, 0}, {"Glides, 7 voices, 15 ct", 6, 1}, {"Pitch jumps without a new note, 7 voices, 15 ct", 5, 2},
                             {"Voices 1, 2, 3, 4, 6, 8, 12, 16 on one held note, 15 ct", 6, 3}, {"Detune from 0 to 50 ct and back, 7 voices", 6, 4}};
// What the part does at time t: key, voices, detune (semitones), the note's number and the amplitude after the oscillators.
static void at(int kind, double t, double secs, double *key, int *voices, double *det, int *note, double *amp) {
    static const int bass[] = {24, 24, 36, 24, 27, 24, 31, 34, 21, 21, 33, 21, 24, 28, 31, 36}, jump[] = {36, 48, 43, 60, 24, 55, 31, 67, 36, 39};
    static const double gk[] = {36, 48, 31, 24, 43}; static const int vs[] = {1, 2, 3, 4, 6, 8, 12, 16};
    *key = 36; *voices = 7; *det = .15; *note = 0; *amp = fmin(1, fmin(t / .003, (secs - t) / .02));
    if (kind == 0) { double s = 5. / 32; int n = (int)(t / s); double u = t - n * s; *note = n; *key = bass[n % 16]; *amp = u < .12 ? fmin(1, u / .002) : fmax(0, 1 - (u - .12) / .012); }
    if (kind == 1) { double s = secs / 5; int n = (int)(t / s); double u = (t - n * s) / .25; *key = n && u < 1 ? gk[n - 1] + (gk[n] - gk[n - 1]) * u : gk[n]; }
    if (kind == 2) { int n = (int)(t / .25); *key = jump[n % 10]; }
    if (kind == 3) *voices = vs[(int)(t / secs * 8) & 7];
    if (kind == 4) *det = .5 * (1 - fabs(2 * t / secs - 1));
}
static void part(const Part *p, int ours) {
    fprintf(list, "%d:%04.1f  %s: %s\n", (int)(len / FS) / 60, fmod((double)len / FS, 60), ours ? "Unison" : "true oscillators", p->name);
    U *u = unew(); double ph = 0, cp[17], gl[17] = {0}, gr[17] = {0}; int last = -1; for (int c = 0; c < 17; c++) cp[c] = 100 - START[c];
    long n = (long)(p->secs * FS); float amps[1024];
    for (long b = 0; b < n; b += 1024) {
        double key, det, amp; int v, note;
        for (int i = 0; i < 1024; i++) {
            at(p->kind, (double)(b + i < n ? b + i : n - 1) / FS, p->secs, &key, &v, &det, &note, &amp); amps[i] = b + i < n ? amp : 0;
            if (note != last) { ph = 0; for (int c = 0; c < 17; c++) cp[c] = 100 - START[c]; last = note; }
            double inc = kf(key) / FS;
            if (ours) { u->in[2 * i] = u->in[2 * i + 1] = blsaw(ph, inc); ph += inc; for (int s = 0; s < 2; s++) u->pit[2 * i + s] = (key - 60) / 120; if (i % 4 == 0) { u->det[i / 4] = det; u->wid[i / 4] = 1; } }
            else {
                static Set s; static int sn; if (sn != v) { s = mkset(v, 1); sn = v; }
                double l = 0, r = 0, k = b + i ? 1. / (.008 / 3 * FS) : 1;
                for (int c = 0; c < 17; c++) { gl[c] += (s.l[c] - gl[c]) * k; gr[c] += (s.r[c] - gr[c]) * k; double f = kf(key + s.pos[c] * det) / FS; if (gl[c] + gr[c] > 1e-6) { double x = blsaw(cp[c], f); l += gl[c] * x; r += gr[c] * x; } cp[c] += f; }
                mix[2 * (len + i)] = l * amp; mix[2 * (len + i) + 1] = r * amp;
            }
        }
        if (ours) { u->voices = v; ublock(u); for (int i = 0; i < 2048; i++) mix[2 * len + i] = u->out[i] * amps[i / 2]; }
        len += 1024;
    }
    ufree(u); len += FS / 2;
}
int main(int argc, char **argv) {
    mix = calloc(2 * MAXN, 4); list = stdout;
    for (int i = 0; i < 5; i++) for (int o = 0; o < 2; o++) part(PARTS + i, o);
    enum { T = 385 }; static double h[T]; double sum = 0;       // 4:1, a windowed sinc at 21.5 kHz
    for (int i = 0; i < T; i++) { double x = i - T / 2, w = .42 - .5 * cos(2 * PI * i / (T - 1)) + .08 * cos(4 * PI * i / (T - 1)); h[i] = w * (x ? sin(2 * PI * 21500 / FS * x) / x : 2 * PI * 21500 / FS); sum += h[i]; }
    long m = len / 4; float *o = calloc(2 * m, 4); double pk = 0;
    for (long i = 0; i < m; i++) for (int s = 0; s < 2; s++) { double a = 0; for (int j = 0; j < T; j++) { long k = 4 * i + j - T / 2; if (k >= 0 && k < len) a += h[j] * mix[2 * k + s]; } o[2 * i + s] = a / sum; pk = fmax(pk, fabs(a / sum)); }
    double g = pow(10, -7 / 20.) / pk; FILE *f = fopen(argv[1], "wb"); if (!f) return 1;
    uint32_t bytes = m * 6, v; uint16_t q;
#define W4(x) v = x, fwrite(&v, 4, 1, f)
#define W2(x) q = x, fwrite(&q, 2, 1, f)
    fwrite("RIFF", 1, 4, f); W4(36 + bytes); fwrite("WAVEfmt ", 1, 8, f); W4(16); W2(1); W2(2); W4(48000); W4(288000); W2(6); W2(24); fwrite("data", 1, 4, f); W4(bytes);
    for (long i = 0; i < 2 * m; i++) { int32_t x = (int32_t)lrint(o[i] * g * 8388607); fwrite(&x, 3, 1, f); }
    fclose(f); printf("%.1f s, 48 kHz 24 bit stereo, peak %.1f dBFS\n", m / 48000., 20 * log10(pk * g)); return 0;
}
