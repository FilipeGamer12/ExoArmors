#version 150
// Luz do mod por cima da imagem pronta de um pacote de shaders. Sampler0: profundidade so do que e solido; Sampler1: a do quadro inteiro, com a mao do jogador, que fica espremida bem na frente.
uniform sampler2D Sampler0; uniform sampler2D Sampler1; uniform vec4 ColorModulator;
in vec4 tint; out vec4 fragColor;
void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    if (gl_FragCoord.z > texelFetch(Sampler0, at, 0).r || texelFetch(Sampler1, at, 0).r < 0.5626 || tint.a <= 0.0) discard;
    fragColor = tint * ColorModulator;
}
