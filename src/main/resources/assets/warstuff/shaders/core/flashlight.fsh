#version 150

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D ShadowMap;
uniform mat4 InverseViewProjection;
uniform vec3 BeamOrigin;
uniform vec3 BeamForward;
uniform vec3 BeamRight;
uniform vec3 BeamUp;
uniform float BeamRange;
uniform float BeamSlope;

in vec2 uv;
out vec4 fragColor;

const float VolumeNear = 0.055;
const float VolumeFar = 6.8;

float shadowVisibility(ivec2 cell, ivec2 size, float axial) {
    float hit = texelFetch(ShadowMap, clamp(cell, ivec2(0), size - 1), 0).r * BeamRange;
    return 1.0 - smoothstep(0.12, 0.22, axial - hit);
}

vec2 coneCoordinates(vec3 offset, float axial) {
    return vec2(dot(offset, BeamRight), dot(offset, BeamUp)) / (axial * BeamSlope);
}

float surfaceShadow(vec2 inCone, float axial) {
    // Compare each shadow sample before interpolating to avoid glowing through an edge.
    ivec2 size = textureSize(ShadowMap, 0);
    vec2 samplePos = (inCone * 0.5 + 0.5) * vec2(size) - 0.5;
    ivec2 cell = ivec2(floor(samplePos));
    vec2 f = fract(samplePos);
    float shadeLow = mix(shadowVisibility(cell, size, axial), shadowVisibility(cell + ivec2(1, 0), size, axial), f.x);
    float shadeHigh = mix(shadowVisibility(cell + ivec2(0, 1), size, axial),
            shadowVisibility(cell + ivec2(1, 1), size, axial), f.x);
    return mix(shadeLow, shadeHigh, f.y);
}

float surfaceLight(vec3 offset) {
    float axial = dot(offset, BeamForward);
    if (axial <= 0.04 || axial >= BeamRange) {
        return 0.0;
    }
    vec2 inCone = coneCoordinates(offset, axial);
    float radius = length(inCone);
    if (radius >= 1.0) {
        return 0.0;
    }
    float beam = surfaceShadow(inCone, axial) * (1.0 - smoothstep(0.32, 1.0, radius));
    return beam * (1.0 - smoothstep(BeamRange - 1.8, BeamRange, axial)) / (1.0 + 0.005 * axial * axial);
}

vec2 volumeInterval(vec3 start, vec3 ray, float sceneDistance) {
    float startAxis = dot(start, BeamForward);
    float rayAxis = dot(ray, BeamForward);
    vec2 interval = vec2(0.0, sceneDistance);
    if (abs(rayAxis) > 1e-5) {
        vec2 slab = (vec2(VolumeNear, VolumeFar) - startAxis) / rayAxis;
        interval.x = max(interval.x, min(slab.x, slab.y));
        interval.y = min(interval.y, max(slab.x, slab.y));
    } else if (startAxis < VolumeNear || startAxis > VolumeFar) {
        return vec2(0.0);
    }
    if (interval.y <= interval.x) {
        return vec2(0.0);
    }

    // Clip against the quadratic for the cone. The axial slab keeps only the forward cone.
    float cone = 1.0 + BeamSlope * BeamSlope;
    float a = 1.0 - cone * rayAxis * rayAxis;
    float b = dot(start, ray) - cone * startAxis * rayAxis;
    float c = dot(start, start) - cone * startAxis * startAxis;
    if (abs(a) < 1e-5) {
        if (abs(b) < 1e-5) {
            return c <= 0.0 ? interval : vec2(0.0);
        }
        float root = -c / (2.0 * b);
        return b > 0.0 ? vec2(interval.x, min(interval.y, root)) : vec2(max(interval.x, root), interval.y);
    }
    float discriminant = b * b - a * c;
    if (discriminant < 0.0) {
        return a < 0.0 ? interval : vec2(0.0);
    }
    vec2 roots = (-b + vec2(-1.0, 1.0) * sqrt(discriminant)) / a;
    if (a > 0.0) {
        return vec2(max(interval.x, roots.x), min(interval.y, roots.y));
    }
    vec2 before = vec2(interval.x, min(interval.y, roots.y));
    vec2 after = vec2(max(interval.x, roots.x), interval.y);
    return before.y - before.x > after.y - after.x ? before : after;
}

float airGlow(vec3 start, vec3 ray, float sceneDistance) {
    vec2 interval = volumeInterval(start, ray, sceneDistance);
    if (interval.y <= interval.x) {
        return 0.0;
    }
    const int steps = 8;
    float stepSize = (interval.y - interval.x) / float(steps);
    float density = 0.0;
    for (int i = 0; i < steps; ++i) {
        vec3 samplePoint = start + ray * (interval.x + (float(i) + 0.5) * stepSize);
        float axial = dot(samplePoint, BeamForward);
        vec2 inCone = coneCoordinates(samplePoint, axial);
        float falloff = 1.0 - smoothstep(0.12, 1.0, length(inCone));
        float fade = smoothstep(VolumeNear, 0.19, axial) * (1.0 - smoothstep(4.5, VolumeFar, axial));
        float nearGain = 0.65 + 2.1 / (0.65 + axial);
        density += falloff * fade * nearGain * surfaceShadow(inCone, axial);
    }
    return 0.084 * (1.0 - exp(-density * stepSize * 0.85));
}

vec3 unproject(vec2 ndc, float depth) {
    vec4 point = InverseViewProjection * vec4(ndc, depth, 1.0);
    return point.xyz / point.w;
}

void main() {
    float depth = texture(SceneDepth, uv).r;
    vec2 ndc = uv * 2.0 - 1.0;
    vec3 near = unproject(ndc, -1.0);
    vec3 point = unproject(ndc, depth * 2.0 - 1.0);
    vec3 view = point - near;
    float distance = length(view);
    if (distance < 1e-4) {
        discard;
    }
    float spot = depth < 1.0 ? surfaceLight(point - BeamOrigin) : 0.0;
    float glow = airGlow(near - BeamOrigin, view / distance, distance);
    if (spot + glow < 1e-5) {
        discard;
    }
    vec3 color = texture(SceneColor, uv).rgb;
    float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 brightness = (color * 3.8 + 0.036) * spot * (1.0 - smoothstep(0.22, 0.77, luminance));
    vec3 scatter = vec3(glow * (1.0 - smoothstep(0.1, 0.48, luminance)));
    vec3 beam = (brightness + scatter) * 1.30 * vec3(1.0, 0.98, 0.92);
    fragColor = vec4(min(beam, 1.0 - color), 0.0);
}
