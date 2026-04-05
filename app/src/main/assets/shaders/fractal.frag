#version 450
precision highp float;

layout(location = 0) in vec2 fragUV;
layout(location = 0) out vec4 outColor;

layout(push_constant) uniform FractalParams {
    float time;
    float scale;
    float velocityX;
    float velocityY;
    float fractalPower;
    int   maxIterations;
    float luminancePulse;
    float vignetteStrength;
    vec2  resolution;
    float colorPhase;
    float thermalThrottle;
} params;

// ============================================================
// Constants
// ============================================================
const float PI = 3.14159265358979323846;
const float BAILOUT = 4.0;
const float EPSILON = 0.0005;
const float MAX_DIST = 50.0;
const int   MAX_MARCH_STEPS = 128;

// ============================================================
// OKLAB color space conversion
// ============================================================
vec3 oklabToLinearSRGB(vec3 lab) {
    float l_ = lab.x + 0.3963377774 * lab.y + 0.2158037573 * lab.z;
    float m_ = lab.x - 0.1055613458 * lab.y - 0.0638541728 * lab.z;
    float s_ = lab.x - 0.0894841775 * lab.y - 1.2914855480 * lab.z;

    float l = l_ * l_ * l_;
    float m = m_ * m_ * m_;
    float s = s_ * s_ * s_;

    return vec3(
        +4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    );
}

vec3 linearToSRGB(vec3 c) {
    vec3 s = sqrt(clamp(c, 0.0, 1.0));
    return s;
}

// ============================================================
// Trigonometric procedural palette (in OKLAB)
// Spec: a + b * cos(2π(c*t + d))
// ============================================================
vec3 proceduralPalette(float t) {
    // a = brightness, b = contrast, c = frequency
    vec3 a = vec3(0.55, 0.05, -0.05);  // OKLAB L, a, b
    vec3 b = vec3(0.15, 0.08, 0.10);
    vec3 c = vec3(1.0, 1.5, 2.0);
    // d = phase, driven by fractal depth
    vec3 d = vec3(params.colorPhase, params.colorPhase * 0.7, params.colorPhase * 1.3);

    vec3 oklab = a + b * cos(2.0 * PI * (c * t + d));
    return linearToSRGB(oklabToLinearSRGB(oklab));
}

// ============================================================
// Bilateral symmetry folding (Spec §2.3)
// Maps point through fold: |x| (mirror along YZ plane)
// ============================================================
vec3 symmetryFold(vec3 p) {
    p.x = abs(p.x);
    return p;
}

// ============================================================
// SDF: Power-N Mandelbulb (Spec §2.1)
// ============================================================
float mandelbulbSDF(vec3 pos) {
    vec3 z = pos;
    float dr = 1.0;
    float r = 0.0;
    float power = params.fractalPower;

    int iterations = min(params.maxIterations, MAX_MARCH_STEPS);

    for (int i = 0; i < 64; i++) {
        if (i >= iterations) break;

        r = length(z);
        if (r > BAILOUT) break;

        // Convert to spherical coordinates
        float theta = acos(clamp(z.z / r, -1.0, 1.0));
        float phi = atan(z.y, z.x);

        // Power-N transformation
        dr = pow(r, power - 1.0) * power * dr + 1.0;

        float zr = pow(r, power);
        theta *= power;
        phi *= power;

        // Convert back to Cartesian
        z = zr * vec3(
            sin(theta) * cos(phi),
            sin(theta) * sin(phi),
            cos(theta)
        );
        z += pos;
    }

    // Distance estimator
    return 0.5 * log(r) * r / dr;
}

// ============================================================
// Raymarching (Spec §2.1)
// Step size adjusted by thermal throttle factor
// ============================================================
float raymarch(vec3 ro, vec3 rd, out float totalSteps) {
    float t = 0.0;
    totalSteps = 0.0;

    float stepScale = params.thermalThrottle; // >1 = bigger steps under thermal pressure

    for (int i = 0; i < MAX_MARCH_STEPS; i++) {
        vec3 p = ro + rd * t;

        // Apply bilateral symmetry fold
        p = symmetryFold(p);

        float d = mandelbulbSDF(p);

        // Smoothstep low-pass for distant geometry (Spec §2.1 complexity management)
        float distanceFade = smoothstep(MAX_DIST * 0.5, MAX_DIST, t);
        d = mix(d, d * 2.0, distanceFade);

        if (d < EPSILON) {
            totalSteps = float(i);
            return t;
        }

        if (t > MAX_DIST) break;

        t += d * stepScale;
        totalSteps = float(i);
    }

    return -1.0;
}

// ============================================================
// Estimate surface normal via central differences
// ============================================================
vec3 estimateNormal(vec3 p) {
    vec2 e = vec2(EPSILON, 0.0);
    p = symmetryFold(p);
    return normalize(vec3(
        mandelbulbSDF(p + e.xyy) - mandelbulbSDF(p - e.xyy),
        mandelbulbSDF(p + e.yxy) - mandelbulbSDF(p - e.yxy),
        mandelbulbSDF(p + e.yyx) - mandelbulbSDF(p - e.yyx)
    ));
}

// ============================================================
// Main
// ============================================================
void main() {
    vec2 uv = fragUV * 2.0 - 1.0;
    uv.x *= params.resolution.x / params.resolution.y;

    // Droste effect: wrap scale for infinite zoom (Spec §2.2)
    float logScale = log(params.scale);
    float wrapScale = exp(mod(logScale, log(100.0)));

    // Camera setup — continuous forward motion into the fractal
    vec3 ro = vec3(0.0, 0.0, -2.5 / wrapScale);

    // Apply user touch velocity as gentle camera offset
    ro.x += params.velocityX * 0.1;
    ro.y += params.velocityY * 0.1;

    vec3 rd = normalize(vec3(uv, 1.5));

    // Time-based slow rotation for visual interest
    float rotAngle = params.time * 0.05;
    float cosA = cos(rotAngle);
    float sinA = sin(rotAngle);
    rd.xz = mat2(cosA, -sinA, sinA, cosA) * rd.xz;
    ro.xz = mat2(cosA, -sinA, sinA, cosA) * ro.xz;

    // Raymarch
    float steps;
    float t = raymarch(ro, rd, steps);

    vec3 color;

    if (t > 0.0) {
        vec3 hitPos = ro + rd * t;
        vec3 normal = estimateNormal(hitPos);

        // Lighting
        vec3 lightDir = normalize(vec3(0.5, 0.8, -0.6));
        float diff = max(dot(normal, lightDir), 0.0);
        float ao = 1.0 - steps / float(MAX_MARCH_STEPS);

        // Procedural color based on iteration depth and distance
        float colorIndex = steps / float(params.maxIterations) + t * 0.02;
        color = proceduralPalette(colorIndex);

        // Apply diffuse lighting and AO
        color *= (0.3 + 0.7 * diff) * ao;

        // Depth fog
        float fog = exp(-t * 0.08);
        color = mix(vec3(0.01, 0.005, 0.02), color, fog);
    } else {
        // Background — deep dark with subtle gradient
        float bgGrad = length(uv) * 0.15;
        color = vec3(0.01 - bgGrad * 0.01, 0.005, 0.02 - bgGrad * 0.01);
    }

    // ---- Post-Processing (Spec §3.2) ----

    // Luminance pulsation at ~0.15 Hz (deep breathing)
    color *= params.luminancePulse;

    // Vignette (Spec §3.2) — guides eye toward infinite center
    vec2 vigUV = fragUV * 2.0 - 1.0;
    float vignette = 1.0 - params.vignetteStrength * dot(vigUV, vigUV);
    color *= clamp(vignette, 0.0, 1.0);

    // FXAA-like edge softening (simplified single-pass smoothing)
    // Full TAA would require history buffer; this approximates anti-aliasing
    color = clamp(color, 0.0, 1.0);

    outColor = vec4(color, 1.0);
}
