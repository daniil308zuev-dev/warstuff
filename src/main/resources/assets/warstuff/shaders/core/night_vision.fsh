#version 150

uniform sampler2D SceneColor;
uniform vec2 FrameSize;
uniform float Phase;
uniform float Exposure;
uniform float Lowered;

in vec2 uv;
out vec4 fragColor;

float luminance(vec3 rgb) {
    return dot(rgb, vec3(0.24, 0.66, 0.10));
}

float grain(vec2 p) {
    vec3 a = fract(vec3(p, floor(Phase * 1.4)) * vec3(.1031, .11369, .13787));
    a += dot(a, a.yzx + 19.19);
    return fract((a.x + a.y) * a.z) - .5;
}

float bright(vec2 at) {
    float v = luminance(texture(SceneColor, clamp(at, vec2(.001), vec2(.999))).rgb);
    return smoothstep(.44, .88, v);
}

void main() {
    vec3 original = texture(SceneColor, uv).rgb;
    float signal = luminance(original);
    // Short, local halo around lamps. The gain also falls as the eyes adapt.
    vec2 delta = vec2(FrameSize.y / FrameSize.x, 1.0);
    float bloom = 0.;
    for (int i = 0; i < 8; i++) {
        float theta = .785398 * float(i);
        vec2 dir = vec2(cos(theta), sin(theta)) * delta;
        bloom += bright(uv + dir * .008) + .45 * bright(uv + dir * .023);
    }
    bloom *= .032;
    float gain = mix(16., 3.2, Exposure);
    float value = 1.0 - exp(-max(0.,signal - .004) * gain);
    value += (grain(floor(gl_FragCoord.xy)) * .072 + grain(floor(gl_FragCoord.xy/2.0)) * .026)
            * (1. - value * .55);
    value += bloom * (1. - .53 * Exposure);
    vec3 phosphor = mix(vec3(.005,.028,.022), vec3(.19,.93,.48), clamp(value, 0., 1.));
    phosphor += vec3(.64,.13,.47) * smoothstep(.74,1.22,value);
    phosphor += vec3(.33,.08,.32) * smoothstep(.55,.93,signal);
    // Wide overlapping oculars, soft falloff and a narrow inner rim.
    vec2 p = (uv * 2. - 1.) / delta;
    p.y -= 1.15 * (1. - Lowered);
    float aspect = 1. / delta.x;
    float offset = max(0., aspect - 1.12) * .8;
    vec2 q = vec2(max(0., abs(p.x) - offset), p.y);
    q.x /= aspect - offset;
    float radius = length(q);
    phosphor *= 1. - .46 * smoothstep(.52,1.04,radius);
    phosphor += vec3(.055,.18,.09) * smoothstep(.968,.99,radius);
    phosphor = mix(phosphor, vec3(.006,.013,.011), smoothstep(.984,1.013,radius));
    fragColor = vec4(mix(original,phosphor,smoothstep(.25,.98,Lowered)),1.);
}
