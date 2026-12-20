#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;
in vec2 sampleFootprint;

out vec4 fragColor;

const float MIN_FOOTPRINT = 1.0 / 256.0;
const int MAX_FOOTPRINT = 8;
const float FLAT_HALF_WIDTH = 0.5;
const float SMOOTHING_STRENGTH = 0.8;

vec4 fetchClamped(ivec2 position, ivec2 maximumPosition) {
    return texelFetch(Sampler0, clamp(position, ivec2(0), maximumPosition), 0);
}

float filterIntegral(float position) {
    float distance = min(abs(position), 1.0);
    float taperWidth = 1.0 - FLAT_HALF_WIDTH;
    float t = max(0.0, distance - FLAT_HALF_WIDTH) / taperWidth;
    // Integrate a flat center and a smoothstep taper to zero at the footprint edge.
    float taperIntegral = t - t * t * t * (1.0 - 0.5 * t);
    float area = min(distance, FLAT_HALF_WIDTH) + taperWidth * taperIntegral;
    return sign(position) * area / (1.0 + FLAT_HALF_WIDTH);
}

vec4 sampleCoverage(ivec2 textureDimensions) {
    vec2 footprint = fwidth(texCoord0) * vec2(textureDimensions);
    footprint = mix(sampleFootprint, footprint, greaterThan(footprint, vec2(0.0)));
    vec2 radius = clamp(footprint, vec2(MIN_FOOTPRINT), vec2(float(MAX_FOOTPRINT))) * (0.5 * SMOOTHING_STRENGTH);
    vec2 center = texCoord0 * vec2(textureDimensions);
    ivec2 firstTexel = ivec2(floor(center - radius));
    ivec2 pastLastTexel = ivec2(ceil(center + radius));
    ivec2 maximumPosition = textureDimensions - ivec2(1);
    if (all(equal(pastLastTexel, firstTexel + ivec2(1)))) {
        return fetchClamped(firstTexel, maximumPosition);
    }

    int tapCountX = pastLastTexel.x - firstTexel.x;
    float weightsX[MAX_FOOTPRINT + 1];
    float lowerX = -0.5;
    for (int tap = 0; tap < tapCountX; tap++) {
        float upperX = filterIntegral((float(firstTexel.x + tap + 1) - center.x) / radius.x);
        weightsX[tap] = upperX - lowerX;
        lowerX = upperX;
    }

    vec4 accumulated = vec4(0.0);
    float lowerY = -0.5;
    for (int y = firstTexel.y; y < pastLastTexel.y; y++) {
        float upperY = filterIntegral((float(y + 1) - center.y) / radius.y);
        float weightY = upperY - lowerY;
        lowerY = upperY;
        for (int tap = 0; tap < tapCountX; tap++) {
            ivec2 texel = ivec2(firstTexel.x + tap, y);
            accumulated += fetchClamped(texel, maximumPosition) * (weightsX[tap] * weightY);
        }
    }
    return accumulated;
}

void main() {
    vec4 color = sampleCoverage(textureSize(Sampler0, 0)) * vertexColor * ColorModulator;
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color;
}
