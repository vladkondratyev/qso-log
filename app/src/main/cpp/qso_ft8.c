#include "qso_ft8.h"
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <common/monitor.h>
#include <ft8/decode.h>
#include <ft8/encode.h>
#include <ft8/message.h>

#define CANDIDATES 200
#define MESSAGES 100
#define CALLS 1024

// Callsigns heard, by the hash FT8 sends in place of a long one: a ring, the oldest goes first.
static struct { char call[12]; uint32_t hash; } calls[CALLS];
static int calls_next;

static void save_hash(const char* call, uint32_t n22)
{
    for (int i = 0; i < CALLS; ++i)
        if (calls[i].call[0] && calls[i].hash == n22 && !strcmp(calls[i].call, call)) return;
    snprintf(calls[calls_next].call, sizeof(calls[0].call), "%s", call);
    calls[calls_next].hash = n22;
    calls_next = (calls_next + 1) % CALLS;
}

static bool lookup_hash(ftx_callsign_hash_type_t type, uint32_t hash, char* call)
{
    int shift = type == FTX_CALLSIGN_HASH_10_BITS ? 12 : type == FTX_CALLSIGN_HASH_12_BITS ? 10 : 0;
    for (int k = 1; k <= CALLS; ++k) {
        int i = (calls_next - k + CALLS) % CALLS;
        if (calls[i].call[0] && (calls[i].hash >> shift) == hash) { strcpy(call, calls[i].call); return true; }
    }
    call[0] = 0;
    return false;
}

static ftx_callsign_hash_interface_t hashes = { .lookup_hash = lookup_hash, .save_hash = save_hash };

static int cmp_u8(const void* a, const void* b) { return *(const uint8_t*)a - *(const uint8_t*)b; }

// Signal to noise in 2500 Hz: the power at the tones the message is known to have sent, against the median around them.
static int measure(const monitor_t* m, const ftx_candidate_t* c, const ftx_message_t* msg, bool ft4)
{
    const ftx_waterfall_t* wf = &m->wf;
    uint8_t tones[FT4_NN];
    int nn = ft4 ? FT4_NN : FT8_NN;
    if (ft4) ft4_encode(msg->payload, tones); else ft8_encode(msg->payload, tones);
    double sig = 0; int ns = 0;
    static uint8_t around[FT4_NN * 80]; int na = 0;
    for (int i = 0; i < nn; ++i) {
        int b = c->time_offset + i;
        if (b < 0 || b >= wf->num_blocks) continue;
        const uint8_t* row = wf->mag + (size_t)b * wf->block_stride + (c->time_sub * wf->freq_osr + c->freq_sub) * wf->num_bins;
        int t = c->freq_offset + tones[i];
        if (t < 0 || t >= wf->num_bins) continue;
        sig += pow(10, WF_ELEM_MAG(row[t]) / 10); ++ns;
        for (int f = t - 40; f < t + 40; ++f) if (f >= 0 && f < wf->num_bins && na < (int)sizeof(around)) around[na++] = row[f];
    }
    if (!ns || !na) return -24;
    qsort(around, na, 1, cmp_u8);
    // The median of noise power lies 1.6 dB under its mean.
    double noise = pow(10, (WF_ELEM_MAG(around[na / 2]) + 1.6) / 10);
    double s = sig / ns - noise;
    if (s < noise * 0.05) s = noise * 0.05;
    double bin = 1.5 / (m->symbol_period * wf->freq_osr);
    double snr = 10 * log10(s / noise) - 10 * log10(2500 / bin);
    int r = (int)lround(snr);
    return r < -30 ? -30 : r > 49 ? 49 : r;
}

int qso_ft8_decode(const float* sound, int n, bool ft4, qso_decode_t* out, int max)
{
    monitor_config_t cfg = { .f_min = 150, .f_max = 3100, .sample_rate = 12000, .time_osr = 2, .freq_osr = 2,
                             .protocol = ft4 ? FTX_PROTOCOL_FT4 : FTX_PROTOCOL_FT8 };
    monitor_t m;
    monitor_init(&m, &cfg);
    for (int p = 0; p + m.block_size <= n && m.wf.num_blocks < m.wf.max_blocks; p += m.block_size) monitor_process(&m, sound + p);

    static ftx_candidate_t cand[CANDIDATES];
    static ftx_message_t seen[MESSAGES];
    int nc = ftx_find_candidates(&m.wf, CANDIDATES, cand, 8), found = 0;
    if (max > MESSAGES) max = MESSAGES;
    for (int i = 0; i < nc && found < max; ++i) {
        ftx_message_t msg; ftx_decode_status_t st;
        if (!ftx_decode_candidate(&m.wf, &cand[i], 25, &msg, &st)) continue;
        bool dup = false;
        for (int j = 0; j < found && !dup; ++j) dup = !memcmp(seen[j].payload, msg.payload, sizeof(msg.payload));
        if (dup) continue;
        char text[FTX_MAX_MESSAGE_LENGTH + 1] = { 0 };
        ftx_message_offsets_t off;
        if (ftx_message_decode(&msg, &hashes, text, &off) != FTX_MESSAGE_RC_OK || !text[0]) continue;
        qso_decode_t* o = &out[found];
        o->snr = measure(&m, &cand[i], &msg, ft4);
        o->dt = (cand[i].time_offset + (float)cand[i].time_sub / m.wf.time_osr) * m.symbol_period - 0.5f - 0.9f * m.symbol_period;
        o->freq = (m.min_bin + cand[i].freq_offset + (float)cand[i].freq_sub / m.wf.freq_osr) / m.symbol_period;
        snprintf(o->text, sizeof(o->text), "%s", text);
        seen[found++] = msg;
    }
    monitor_free(&m);
    return found;
}

int32_t pack_basecall(const char* callsign, int length); // message.c

// A callsign that fits the ordinary message; a longer one (R2026NY, UE75DEMO, DL/R0ABC) goes there only as a hash.
static bool ordinary(const char* call)
{
    int n = (int)strlen(call);
    if (n > 2 && (!strcmp(call + n - 2, "/P") || !strcmp(call + n - 2, "/R"))) n -= 2;
    return pack_basecall(call, n) >= 0;
}

/*
 * The library puts a long callsign of ours as a hash even into a CQ or a first call, where nobody has heard it yet and
 * so nobody can read it. Those, and the closing RR73/73, go as type 4, the callsign in full, as WSJT-X sends them.
 */
static ftx_message_rc_t pack(ftx_message_t* msg, const char* text)
{
    char a[16] = "", b[16] = "", c[16] = "", d[16] = "", rest[4] = "";
    int n = sscanf(text, "%15s %15s %15s %15s %3s", a, b, c, d, rest);
    if (n >= 2 && n <= 4) {
        bool cq = !strcmp(a, "CQ");
        // "CQ DX CALL GRID": the word between is lost with a long callsign.
        bool word = cq && n >= 3 && strlen(b) <= 4 && strlen(c) > 4;
        const char *de = word ? c : b, *extra = word ? d : c;
        bool report = extra[0] == '-' || extra[0] == '+' || (extra[0] == 'R' && (extra[1] == '-' || extra[1] == '+'));
        if ((cq || n <= 3) && !report && strlen(de) >= 3 && strlen(de) <= 11 && strlen(a) <= 11 && !ordinary(de))
            return ftx_message_encode_nonstd(msg, &hashes, cq ? "CQ" : a, de, extra);
    }
    return ftx_message_encode(msg, &hashes, text);
}

int qso_ft8_encode(const char* text, float f0, bool ft4, int rate, float** out)
{
    *out = NULL;
    ftx_message_t msg;
    if (pack(&msg, text) != FTX_MESSAGE_RC_OK) return 0;
    uint8_t tones[FT4_NN];
    int nn = ft4 ? FT4_NN : FT8_NN;
    if (ft4) ft4_encode(msg.payload, tones); else ft8_encode(msg.payload, tones);
    int sp = (int)lround(rate * (ft4 ? FT4_SYMBOL_PERIOD : FT8_SYMBOL_PERIOD)), total = nn * sp;
    float bt = ft4 ? 1.0f : 2.0f;
    float *dphi = calloc(total + 2 * sp, sizeof(float)), *pulse = malloc(3 * sp * sizeof(float)), *s = malloc(total * sizeof(float));
    if (!dphi || !pulse || !s) { free(dphi); free(pulse); free(s); return 0; }
    const float k = 5.336446f; // pi * sqrt(2 / ln 2)
    for (int i = 0; i < 3 * sp; ++i) { float t = i / (float)sp - 1.5f; pulse[i] = (erff(k * bt * (t + 0.5f)) - erff(k * bt * (t - 0.5f))) / 2; }
    float peak = (float)(2 * M_PI / sp);
    for (int i = -1; i <= nn; ++i) {
        int tone = tones[i < 0 ? 0 : i >= nn ? nn - 1 : i];
        for (int j = 0; j < 3 * sp; ++j) { int at = i * sp + j; if (at >= 0 && at < total + 2 * sp) dphi[at] += peak * tone * pulse[j]; }
    }
    double phi = 0, base = 2 * M_PI * f0 / rate;
    for (int i = 0; i < total; ++i) { s[i] = (float)sin(phi); phi = fmod(phi + base + dphi[i + sp], 2 * M_PI); }
    int ramp = sp / 8;
    for (int i = 0; i < ramp; ++i) { float e = (1 - cosf((float)M_PI * i / ramp)) / 2; s[i] *= e; s[total - 1 - i] *= e; }
    free(dphi); free(pulse);
    *out = s;
    return total;
}
