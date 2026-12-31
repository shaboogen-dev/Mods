#include "lib.h"
#include "ref.h"
// The same held chord (C3 E3 G3 C4) and bass note (C1) in each detune style: unfiltered saws, 7 voices, Detune at 30 ct, full width,
// Unison mode, one gain for the whole file. Planetary's knob is bent, so its copies sit closer there; a last part has it at 65 ct,
// where its outermost copies are about as far out as the others'. Oracle's chord is held longer, for its slow movement.
enum { FS = 192000, MAXN = 75 * FS };
static float *mix; static long len;
static const char *SN[] = {"Original", "Planetary", "Affliction", "Oracle", "Planetary, Detune at 65 ct"};
static void part(int s, const double *keys, int notes, double secs, double amp, const char *what) {
    printf("%d:%04.1f  %s, %s\n", (int)(len / FS) / 60, fmod((double)len / FS, 60), SN[s], what);
    long n = (long)(secs * FS);
    for (int k = 0; k < notes; k++) {
        U *u = unew(); u->style = s == 4 ? 1 : s; u->playing = 1; for (int i = 0; i < BS; i++) u->beats[i] = floor(len / (double)FS * 2); double ph = 0, f = kf(keys[k]) / FS; ufill(u->pit, 2048, (keys[k] - 60) / 120); ufill(u->det, BS, s == 4 ? .65 : .3); ufill(u->wid, BS, 1);
        for (long b = 0; b < n; b += 1024) { for (int i = 0; i < 1024; i++) { u->in[2 * i] = u->in[2 * i + 1] = blsaw(ph, f); ph += f; } ublock(u);
            for (int i = 0; i < 1024; i++) { double t = (b + i) / (double)FS, g = amp * fmax(0, fmin(1, fmin(t / .003, (secs - t) / .08))); for (int c = 0; c < 2; c++) mix[2 * (len + b + i) + c] += u->out[2 * i + c] * g; } }
        ufree(u);
    }
    len += n + FS * 3 / 10;
}
int main(int argc, char **argv) {
    mix = calloc(2 * MAXN, 4); static const double chord[] = {48, 52, 55, 60}, bass[] = {24};
    for (int s = 0; s < 5; s++) part(s, chord, 4, s == 3 ? 14 : 4.5, .5, "chord"), part(s, bass, 1, 3, 1, "bass note");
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
