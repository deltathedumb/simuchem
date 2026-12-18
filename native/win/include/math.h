#ifndef VITRA_WIN_MATH_H
#define VITRA_WIN_MATH_H
__declspec(dllimport) double exp(double);
__declspec(dllimport) double expm1(double);
__declspec(dllimport) double log(double);
__declspec(dllimport) double log10(double);
__declspec(dllimport) double pow(double, double);
__declspec(dllimport) double sqrt(double);
__declspec(dllimport) double cbrt(double);
__declspec(dllimport) double sin(double);
__declspec(dllimport) double cos(double);
__declspec(dllimport) double tan(double);
__declspec(dllimport) double atan(double);
__declspec(dllimport) double atan2(double, double);
__declspec(dllimport) double floor(double);
__declspec(dllimport) double ceil(double);
__declspec(dllimport) double round(double);
__declspec(dllimport) double fmod(double, double);
__declspec(dllimport) double fmax(double, double);
__declspec(dllimport) double fmin(double, double);
static inline double fabs(double x) { return __builtin_fabs(x); }
static inline double vitra_hypot(double x, double y) {
  x = fabs(x); y = fabs(y); double m = x > y ? x : y, n = x > y ? y : x;
  if (m == 0 || m != m || m == __builtin_inf()) return m == __builtin_inf() || n == __builtin_inf() ? __builtin_inf() : m + n;
  double r = n / m; return m * sqrt(1 + r * r); }
#define hypot vitra_hypot
#define NAN __builtin_nan("")
#define INFINITY __builtin_inf()
#define HUGE_VAL __builtin_huge_val()
#define isnan(x) __builtin_isnan(x)
#define isinf(x) __builtin_isinf(x)
#define isfinite(x) __builtin_isfinite(x)
#define M_PI 3.14159265358979323846
#define M_LN10 2.30258509299404568402
#endif
