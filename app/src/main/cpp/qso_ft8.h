// FT8 and FT4 for QSO-LOG over ft8_lib (MIT, Karlis Goba). One thread at a time: the callers hold a lock.
#ifndef QSO_FT8_H
#define QSO_FT8_H
#include <stdbool.h>
typedef struct { int snr; float dt; float freq; char text[48]; } qso_decode_t;
// Decodes one slot of mono sound at 12 kHz that begins with the slot; returns how many messages came out.
int qso_ft8_decode(const float* sound, int n, bool ft4, qso_decode_t* out, int max);
// The sound of a message; returns the number of samples (malloc'ed into *out), 0 when the text cannot be sent.
int qso_ft8_encode(const char* text, float f0, bool ft4, int rate, float** out);
#endif
