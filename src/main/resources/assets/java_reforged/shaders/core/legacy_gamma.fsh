#version 330

// Standalone equivalent of Legacy Gamma Enhanced (no #moj_import required).
// Legacy Gamma Enhanced - settings (Minecraft Java 26.2)
// Strength is still provided by the original Java-side LegacyGammaConfig.
// Values below are compile-time options: no Java changes are necessary.

// 0.0 = original gamma-only appearance; 1.0 = full color look.
#define LEGACY_LOOK_AMOUNT 0.55

// 1: Strength=0.5 is a true neutral point for gamma AND the color look.
// 0: color look is applied independently of the gamma slider.
#define LEGACY_LINK_LOOK_TO_GAMMA 1

// Subtle tone shaping. These are intentionally much gentler than Legacy Tone.
#define LEGACY_CONTRAST 0.20
#define LEGACY_SATURATION 0.98
#define LEGACY_WARMTH 0.55
#define LEGACY_SHADOW_DEPTH 0.09
#define LEGACY_HIGHLIGHT_ROLLOFF 0.18

// Optional edge-aware presentation sharpening. 0.0 disables extra texture reads.
// For split-screen / pixel-art HUD, keeping this at 0.0 is recommended.
#define LEGACY_ENABLE_SHARPEN 0
#define LEGACY_SHARPEN_STRENGTH 0.20

// Static, pixel-locked interleaved-gradient noise before final RGBA8 conversion.
// 0 disables the dither. 1 enables it. 1.0 = +/- 0.5 LSB of noise.
#define LEGACY_ENABLE_DITHER 1
#define LEGACY_DITHER_AMOUNT 1.0

// Original gamma response - preserved.
float legacyGammaExponent(float strength) {
    float s = clamp(strength, 0.0, 1.0);
    // Exponent is exactly 1.0 at s=0.5.
    return 1.25 / (0.5 + 1.5 * s);
}

vec3 legacyApplyGamma(vec3 rgb, float strength) {
    return pow(max(rgb, vec3(0.0)), vec3(legacyGammaExponent(strength)));
}

// Gentle endpoint-preserving grade: does not replace Minecraft's actual lighting.
float legacyLookWeight(float strength) {
    float amount = clamp(LEGACY_LOOK_AMOUNT, 0.0, 1.0);
#if LEGACY_LINK_LOOK_TO_GAMMA
    amount *= clamp(abs(clamp(strength, 0.0, 1.0) - 0.5) * 2.0, 0.0, 1.0);
#endif
    return amount;
}

vec3 legacyApplyColorLook(vec3 inputColor, float strength) {
    float amount = legacyLookWeight(strength);
    vec3 c = clamp(inputColor, 0.0, 1.0);

    // S-curve with fixed black, mid-grey and white points.
    c += (LEGACY_CONTRAST * amount) * (c * (1.0 - c)) * (2.0 * c - 1.0);

    float luminance = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(luminance), c, mix(1.0, LEGACY_SATURATION, amount));

    // Per-channel tint vanishes at exact 0 and 1: no clipped highlights/raised blacks.
    vec3 warmTint = vec3(0.06, 0.012, -0.07) * LEGACY_WARMTH * amount;
    c += warmTint * c * (1.0 - c);

    luminance = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float shadowMask = 1.0 - smoothstep(0.07, 0.42, luminance);
    c *= 1.0 - LEGACY_SHADOW_DEPTH * amount * shadowMask;

    // Gentle rolloff in brighter tones; pure white stays pure white.
    vec3 highMask = smoothstep(vec3(0.64), vec3(0.96), c);
    c -= LEGACY_HIGHLIGHT_ROLLOFF * amount * 0.24 * highMask * (1.0 - c);

    return clamp(c, 0.0, 1.0);
}

// One-pass optional unsharp mask (screen-space): 4 extra taps when enabled.
vec3 legacyApplySharpen(sampler2D screenTexture, vec2 uv, vec3 original) {
#if LEGACY_ENABLE_SHARPEN
    vec2 texel = 1.0 / vec2(textureSize(screenTexture, 0));
    vec3 l = texture(screenTexture, uv - vec2(texel.x, 0.0)).rgb;
    vec3 r = texture(screenTexture, uv + vec2(texel.x, 0.0)).rgb;
    vec3 u = texture(screenTexture, uv - vec2(0.0, texel.y)).rgb;
    vec3 d = texture(screenTexture, uv + vec2(0.0, texel.y)).rgb;
    vec3 detail = original - (l + r + u + d) * 0.25;
    float edge = max(max(abs(detail.r), abs(detail.g)), abs(detail.b));
    float edgeWeight = smoothstep(0.01, 0.12, edge);
    return clamp(original + detail * LEGACY_SHARPEN_STRENGTH * edgeWeight, 0.0, 1.0);
#else
    return original;
#endif
}

// Stable screen-space interleaved gradient noise (not animated film grain).
float legacyInterleavedNoise(vec2 pixel) {
    return fract(52.9829189 * fract(dot(floor(pixel), vec2(0.06711056, 0.00583715))));
}

vec3 legacyApplyDither(vec3 inputColor, vec2 pixel) {
    vec3 c = clamp(inputColor, 0.0, 1.0);
#if LEGACY_ENABLE_DITHER
    const float LSB = 1.0 / 255.0;
    // Suppress noise at extreme values so black/white remain stable.
    vec3 mask = step(vec3(0.5 * LSB), c) * step(vec3(0.5 * LSB), vec3(1.0) - c);
    float noise = legacyInterleavedNoise(pixel) - 0.5;
    c += noise * (LEGACY_DITHER_AMOUNT * LSB) * mask;
#endif
    return clamp(c, 0.0, 1.0);
}

layout(std140) uniform LegacyGammaConfig {
    float Strength;
};

uniform sampler2D InSampler;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 source = texture(InSampler, texCoord);
    vec3 color = legacyApplySharpen(InSampler, texCoord, source.rgb);
    color = legacyApplyGamma(color, Strength);
    color = legacyApplyColorLook(color, Strength);
    color = legacyApplyDither(color, gl_FragCoord.xy);
    fragColor = vec4(color, source.a);
}
