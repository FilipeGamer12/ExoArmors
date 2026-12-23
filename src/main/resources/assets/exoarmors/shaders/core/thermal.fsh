#version 150
uniform sampler2D Sampler0; // cena
uniform sampler2D Sampler1; // calor: vermelho e o mundo, verde e o sol
uniform sampler2D Sampler2; // profundidade
uniform mat4 ProjMat; uniform vec2 ScreenSize; uniform float GameTime;
in vec2 uv;
out vec4 fragColor;
float far(vec2 p) { return ProjMat[3][2] / (texture(Sampler2, p).r * 2.0 - 1.0 + ProjMat[2][2]); }
vec3 ramp(float t) {
    vec3 a = vec3(0.012, 0.008, 0.06), b = vec3(0.10, 0.05, 0.42), c = vec3(0.62, 0.06, 0.55), d = vec3(0.98, 0.36, 0.12), e = vec3(1.0, 0.80, 0.18), f = vec3(1.0, 0.99, 0.86);
    return t < 0.25 ? mix(a, b, t / 0.25) : t < 0.5 ? mix(b, c, (t - 0.25) / 0.25) : t < 0.72 ? mix(c, d, (t - 0.5) / 0.22) : t < 0.9 ? mix(d, e, (t - 0.72) / 0.18) : mix(e, f, (t - 0.9) / 0.1);
}
void main() {
    vec2 px = 1.0 / ScreenSize; float z = far(uv), h = texture(Sampler1, uv).r;
    float edge = abs(far(uv + vec2(px.x, 0.0)) + far(uv - vec2(px.x, 0.0)) + far(uv + vec2(0.0, px.y)) + far(uv - vec2(0.0, px.y)) - 4.0 * z) / max(z, 0.1); // contorno do relevo: aparece ate no escuro
    float glow = 0.0; for (int i = 0; i < 16; i++) { float a = float(i) * 2.399963, r = sqrt(float(i) + 0.5) * ScreenSize.y / 210.0; vec2 p = uv + vec2(cos(a), sin(a)) * r * px, q = texture(Sampler1, p).rg; glow += max(q.r, texture(Sampler2, p).r >= 0.99999 ? q.g * 0.8 : 0.0); } glow /= 16.0;
    float luma = dot(texture(Sampler0, uv).rgb, vec3(0.3, 0.59, 0.11)); bool sky = texture(Sampler2, uv).r >= 0.99999;
    float cold = sky ? 0.03 + luma * 0.05 : clamp(0.06 + pow(luma, 0.42) * 0.25 + clamp(edge * 3.0, 0.0, 1.0) * 0.13 + 0.06 * (1.0 - min(z / 40.0, 1.0)), 0.0, 0.38);
    float t = h > 0.0 ? 0.42 + 0.58 * h : max(cold + glow * 0.34, sky ? 0.05 + 0.95 * texture(Sampler1, uv).g : 0.0); t += (fract(sin(dot(floor(uv * ScreenSize / 2.0), vec2(12.9898, 78.233)) + GameTime * 900.0) * 43758.5453) - 0.5) * 0.02;
    fragColor = vec4(ramp(clamp(t, 0.0, 1.0)), 1.0);
}
