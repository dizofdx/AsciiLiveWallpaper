#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require

precision highp float;
precision highp int;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uGlyphAtlas;
uniform sampler2D uPhotoTex;
uniform samplerExternalOES uVideoTex;
uniform mat4 uVideoMatrix;

uniform vec2 uResolution;
uniform vec2 uMediaResolution;
uniform float uTime;

uniform int uSourceMode;      // 0 = Demo, 1 = Photo, 2 = Video
uniform int uDemoPreset;      // 0..9
uniform int uScaleMode;       // 0 = Fill, 1 = Fit
uniform float uColumns;
uniform float uCharCount;     // 2..64 glyphs in 8x8 atlas
uniform float uStrokeWeight;  // 0.5..2.0
uniform float uParallax;      // -0.5..+0.5 launcher scroll

uniform int uColorMode;       // 0 = Monochrome, 1 = Original, 2 = Duotone, 3 = Material You
uniform vec3 uFgColor;
uniform vec3 uBgColor;
uniform float uInvert;
uniform float uBrightness;
uniform float uContrast;
uniform float uGlow;
uniform float uScanlines;

// New GPU post-FX uniforms
uniform int uMatrixRain;      // 0/1
uniform float uEdgeBoost;     // 0..1
uniform float uChromatic;     // 0..1
uniform float uCrtCurvature;  // 0..1
uniform vec2 uTouchPos;       // normalized 0..1 screen coords
uniform float uTouchAge;      // seconds since touch (-1 = inactive)

const float PI = 3.14159265359;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

mat2 rot2(float a) {
    float s = sin(a);
    float c = cos(a);
    return mat2(c, -s, s, c);
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

// --- Demo 0 & 1: Twin Fusilli (standard & XXL) ---
float fusilliStrand(vec2 d, float t, float spinDir, float seed,
                    float R, float halfLen, float grooveFreq, float tilt, vec2 feather) {
    d = rot2(tilt) * d;
    float lenMask = 1.0 - smoothstep(halfLen - feather.y, halfLen, abs(d.y));
    float body = (1.0 - smoothstep(R - feather.x, R, abs(d.x))) * lenMask;
    if (body <= 0.002) return 0.0;

    float theta = asin(clamp(d.x / R, -1.0, 1.0));
    float groovePhase = theta + d.y * grooveFreq + t * spinDir + seed;
    float groove = pow(0.5 + 0.5 * cos(groovePhase), 3.0);
    float lambert = clamp(0.45 + 0.55 * cos(theta - 2.4), 0.0, 1.0);
    float bulge = groove * smoothstep(0.55, 1.0, abs(d.x) / R);
    return body * (0.20 + 0.55 * lambert * (0.35 + 0.65 * groove) + 0.85 * bulge);
}

vec3 demoFusilliPair(vec2 uv, float t,
                     float R, float halfLen, float grooveFreq,
                     float tilt, float rot, float offScale, float offBase, vec2 feather) {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    p.x += uParallax * 0.14;
    vec2 q = rot2(rot) * p;
    float off = offScale * aspect + offBase;
    float sway = 0.02 * sin(t * 0.9);
    float lum =
        fusilliStrand(q - vec2(-off, sway), t,  1.6, 0.0, R, halfLen, grooveFreq, tilt, feather) +
        fusilliStrand(q - vec2( off, -sway), t, -1.6, 1.9, R, halfLen, grooveFreq, tilt, feather);
    lum = clamp(lum, 0.0, 1.0);
    return vec3(0.94, 0.96, 1.0) * lum;
}

vec3 demoFusilli(vec2 uv, float t) {
    return demoFusilliPair(uv, t, 0.10, 0.30, 13.0, 0.55, 0.40, 0.20, 0.05, vec2(0.030, 0.12));
}

vec3 demoFusilliMax(vec2 uv, float t) {
    return demoFusilliPair(uv, t, 0.115, 0.60, 9.0, 0.0, 0.35, 0.31, 0.0, vec2(0.035, 0.14));
}

// --- Demo 2, 3, 4: Twin Cubes, Cubes XXL, Big Cube ---
vec3 cubeVert(vec3 v, float ax, float ay, float az) {
    v.xz = rot2(ay) * v.xz;
    v.yz = rot2(ax) * v.yz;
    v.xy = rot2(az) * v.xy;
    float z = v.z + 3.1;
    return vec3(v.xy / max(z, 0.5) * 1.15, z);
}

float edgeDepthLum(vec2 p, vec3 a, vec3 b) {
    float d = sdSegment(p, a.xy, b.xy);
    float edge = 1.0 - smoothstep(0.004, 0.022, d);
    float near = clamp((3.1 - (a.z + b.z) * 0.5) * 1.6, 0.0, 1.0);
    return edge * mix(0.32, 1.0, near) + exp(-d * 16.0) * 0.12;
}

float cubeWire(vec2 q, float s, float ax, float ay, float az) {
    vec3 a = cubeVert(vec3(-s, -s, -s), ax, ay, az);
    vec3 b = cubeVert(vec3( s, -s, -s), ax, ay, az);
    vec3 c = cubeVert(vec3( s,  s, -s), ax, ay, az);
    vec3 d = cubeVert(vec3(-s,  s, -s), ax, ay, az);
    vec3 e = cubeVert(vec3(-s, -s,  s), ax, ay, az);
    vec3 f = cubeVert(vec3( s, -s,  s), ax, ay, az);
    vec3 g = cubeVert(vec3( s,  s,  s), ax, ay, az);
    vec3 h = cubeVert(vec3(-s,  s,  s), ax, ay, az);

    float lum = 0.0;
    lum += edgeDepthLum(q, a, b);
    lum += edgeDepthLum(q, b, c);
    lum += edgeDepthLum(q, c, d);
    lum += edgeDepthLum(q, d, a);
    lum += edgeDepthLum(q, e, f);
    lum += edgeDepthLum(q, f, g);
    lum += edgeDepthLum(q, g, h);
    lum += edgeDepthLum(q, h, e);
    lum += edgeDepthLum(q, a, e);
    lum += edgeDepthLum(q, b, f);
    lum += edgeDepthLum(q, c, g);
    lum += edgeDepthLum(q, d, h);
    return lum;
}

vec3 demoCubesPair(vec2 uv, float t, float s, float sepX, float sepY) {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    p.x += uParallax * 0.14;
    vec2 cA = vec2(-sepX * aspect,  sepY);
    vec2 cB = vec2( sepX * aspect, -sepY);
    float lum =
        cubeWire(p - cA, s,  t * 0.55,  t * 0.80,  t * 0.30) +
        cubeWire(p - cB, s, -t * 0.50, -t * 0.72, -t * 0.26);
    lum = clamp(lum, 0.0, 1.0);
    return vec3(0.92, 0.98, 1.0) * lum;
}

vec3 demoCubes(vec2 uv, float t) {
    return demoCubesPair(uv, t, 0.16, 0.17, 0.21);
}

vec3 demoCubesMax(vec2 uv, float t) {
    return demoCubesPair(uv, t, 0.27, 0.15, 0.17);
}

vec3 demoWireframeCube(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    p.x += uParallax * 0.14;
    float lum = clamp(cubeWire(p, 0.58, t * 0.65, t * 0.90, t * 0.35), 0.0, 1.0);
    return vec3(0.94, 0.98, 1.0) * lum;
}

// --- Demo 5: Diagonal 3D DNA Double Helix ---
vec3 demoDnaHelix(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    p.x += uParallax * 0.14;
    vec2 q = rot2(-0.68) * p;
    float y = q.y * 5.2 + t * 1.15;
    float radius = 0.21;

    float x1 = sin(y) * radius;
    float z1 = cos(y);
    float x2 = sin(y + PI) * radius;
    float z2 = cos(y + PI);

    float depth1 = 0.55 + 0.45 * z1;
    float depth2 = 0.55 + 0.45 * z2;

    float strand1 = smoothstep(0.048, 0.008, abs(q.x - x1)) * depth1;
    float strand2 = smoothstep(0.048, 0.008, abs(q.x - x2)) * depth2;

    float rungPhase = fract(y * 0.65);
    float rungMask = smoothstep(0.14, 0.02, abs(rungPhase - 0.5));
    float minX = min(x1, x2);
    float maxX = max(x1, x2);
    float insideRung = step(minX, q.x) * step(q.x, maxX);
    float rung = rungMask * insideRung * 0.68;

    float intensity = clamp(max(max(strand1, strand2), rung), 0.0, 1.0);
    vec3 col = mix(vec3(0.75, 0.88, 1.0), vec3(1.0, 1.0, 1.0), intensity);
    return col * intensity;
}

// --- Demo 6: Event Horizon Black Hole + Accretion Disk + Starfield ---
vec3 demoEventHorizon(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    p.x += uParallax * 0.14;
    float r = length(p);
    float angle = atan(p.y, p.x);

    float shadow = smoothstep(0.165, 0.195, r);
    float photonRing = exp(-pow((r - 0.19) * 26.0, 2.0)) * 1.15;

    vec2 diskP = rot2(-0.14) * p;
    diskP.y *= 3.4;
    float diskR = length(diskP);
    float diskAngle = atan(diskP.y, diskP.x);
    float swirl = 0.55 + 0.45 * sin(diskAngle * 4.0 - t * 2.4 + diskR * 18.0);
    float diskBand = exp(-pow((diskR - 0.30) * 9.5, 2.0)) * swirl;
    float frontMask = smoothstep(-0.04, 0.06, -diskP.y);
    float disk = diskBand * mix(shadow, 1.0, frontMask);

    float halo = exp(-pow((r - 0.24) * 14.0, 2.0)) * (0.45 + 0.25 * sin(angle * 3.0 + t * 1.4)) * shadow;

    vec2 starCell = floor((p + vec2(t * 0.012, -t * 0.006)) * 22.0);
    float starRnd = hash21(starCell);
    vec2 starLocal = fract((p + vec2(t * 0.012, -t * 0.006)) * 22.0) - 0.5;
    float star = step(0.955, starRnd) * smoothstep(0.22, 0.04, length(starLocal)) * shadow;
    star *= 0.6 + 0.4 * sin(t * 3.0 + starRnd * 40.0);

    float lum = clamp(photonRing + disk + halo + star * 0.85, 0.0, 1.0);
    vec3 warm = mix(vec3(0.85, 0.82, 0.98), vec3(1.0, 0.94, 0.84), clamp(disk + photonRing, 0.0, 1.0));
    return warm * lum;
}

// --- Demo 7 (NEW): Raymarched 3D ASCII Donut (Torus) ---
float sdTorus(vec3 p, vec2 t) {
    vec2 q = vec2(length(p.xz) - t.x, p.y);
    return length(q) - t.y;
}

float mapTorus(vec3 p, float t) {
    p.xz = rot2(t * 0.85) * p.xz;
    p.yz = rot2(t * 1.15 + 0.4) * p.yz;
    return sdTorus(p, vec2(0.56, 0.23));
}

vec3 demoTorus3D(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0) * 2.0;
    p.x += uParallax * 0.20;
    vec3 ro = vec3(0.0, 0.0, 1.95);
    vec3 rd = normalize(vec3(p, -1.6));

    float dist = 0.0;
    bool hit = false;
    for (int i = 0; i < 20; i++) {
        float d = mapTorus(ro + rd * dist, t);
        if (d < 0.004) {
            hit = true;
            break;
        }
        dist += d;
        if (dist > 3.6) break;
    }

    if (!hit) {
        return vec3(0.0);
    }

    vec3 pos = ro + rd * dist;
    vec2 e = vec2(0.004, 0.0);
    vec3 nor = normalize(vec3(
        mapTorus(pos + e.xyy, t) - mapTorus(pos - e.xyy, t),
        mapTorus(pos + e.yxy, t) - mapTorus(pos - e.yxy, t),
        mapTorus(pos + e.yyx, t) - mapTorus(pos - e.yyx, t)
    ));

    vec3 lightDir = normalize(vec3(0.55, 0.72, 0.45));
    float diff = max(dot(nor, lightDir), 0.0);
    float rim = pow(1.0 - max(dot(nor, -rd), 0.0), 2.5) * 0.42;
    float spec = pow(max(dot(reflect(-lightDir, nor), -rd), 0.0), 14.0) * 0.45;
    float lum = clamp(0.14 + diff * 0.85 + rim + spec, 0.0, 1.0);
    vec3 col = mix(vec3(0.76, 0.88, 1.0), vec3(1.0, 0.96, 0.90), diff);
    return col * lum;
}

// --- Demo 8 (NEW): Perspective Cyber Topo-Wave ---
vec3 demoCyberWave(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    p.x += uParallax * 0.16;

    // Perspective ground plane below horizon
    float horizon = 0.12;
    if (p.y > horizon) {
        // Subtle horizon glow + sun disk
        vec2 sunPos = p - vec2(0.0, horizon + 0.14);
        float sun = smoothstep(0.16, 0.145, length(sunPos));
        float sunBands = step(0.25, fract(sunPos.y * 22.0));
        float horizonGlow = exp(-abs(p.y - horizon) * 14.0) * 0.5;
        float val = clamp(sun * sunBands * 0.88 + horizonGlow, 0.0, 1.0);
        return mix(vec3(0.65, 0.85, 1.0), vec3(1.0, 0.82, 0.65), sun) * val;
    }

    float z = 0.25 / max(horizon - p.y + 0.02, 0.02);
    float x = p.x * z;
    float waveHeight = sin(x * 1.8 + t * 1.4) * cos(z * 1.4 - t * 2.1) * 0.45;
    float gx = abs(fract(x * 1.2) - 0.5);
    float gz = abs(fract((z - t * 1.6) * 0.9) - 0.5);
    float line = max(smoothstep(0.075, 0.01, gx), smoothstep(0.075, 0.01, gz));
    float fade = exp(-z * 0.14);
    float crest = clamp(0.55 + waveHeight, 0.25, 1.0);
    float val = clamp(line * fade * crest + exp(-abs(p.y - horizon) * 14.0) * 0.45, 0.0, 1.0);
    return vec3(0.75, 0.95, 1.0) * val;
}

// --- Demo 9 (NEW): Hyper Tunnel Vortex ---
vec3 demoHyperTunnel(vec2 uv, float t) {
    vec2 p = (uv - 0.5) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    p.x += uParallax * 0.14;

    float r = max(length(p), 0.015);
    float a = atan(p.y, p.x);
    float invR = 0.26 / r;
    float twistedA = a + 0.35 * sin(t * 0.6 + invR * 0.7);

    // Octagonal tunnel rings + radial ribs
    float ringCoord = invR - t * 2.4;
    float ringLine = smoothstep(0.09, 0.015, abs(fract(ringCoord) - 0.5));
    float ribLine = smoothstep(0.08, 0.015, abs(fract(twistedA * 4.0 / PI) - 0.5));
    float depthFade = smoothstep(0.03, 0.28, r);
    float pulse = 0.65 + 0.35 * sin(ringCoord * PI * 2.0);
    float lum = clamp(max(ringLine, ribLine * 0.8) * depthFade * pulse, 0.0, 1.0);
    vec3 col = mix(vec3(0.60, 0.90, 1.0), vec3(1.0, 0.85, 0.98), ringLine);
    return col * lum;
}

// --- Aspect-ratio UV mapping for Photo / Video ---
bool mapMediaUv(vec2 uv, out vec2 mapped) {
    float screenAspect = uResolution.x / max(uResolution.y, 1.0);
    float mediaAspect = uMediaResolution.x / max(uMediaResolution.y, 1.0);

    vec2 centered = uv - 0.5;
    centered.x += uParallax * 0.06;
    if (uScaleMode == 0) {
        if (screenAspect > mediaAspect) {
            centered.y *= mediaAspect / screenAspect;
        } else {
            centered.x *= screenAspect / mediaAspect;
        }
    } else {
        if (screenAspect > mediaAspect) {
            centered.x *= screenAspect / mediaAspect;
        } else {
            centered.y *= mediaAspect / screenAspect;
        }
    }
    mapped = centered + 0.5;
    return mapped.x >= 0.0 && mapped.x <= 1.0 && mapped.y >= 0.0 && mapped.y <= 1.0;
}

vec3 sampleSource(vec2 uv) {
    if (uSourceMode == 0) {
        if (uDemoPreset == 0) return demoFusilli(uv, uTime);
        if (uDemoPreset == 1) return demoFusilliMax(uv, uTime);
        if (uDemoPreset == 2) return demoCubes(uv, uTime);
        if (uDemoPreset == 3) return demoCubesMax(uv, uTime);
        if (uDemoPreset == 4) return demoWireframeCube(uv, uTime);
        if (uDemoPreset == 5) return demoDnaHelix(uv, uTime);
        if (uDemoPreset == 6) return demoEventHorizon(uv, uTime);
        if (uDemoPreset == 7) return demoTorus3D(uv, uTime);
        if (uDemoPreset == 8) return demoCyberWave(uv, uTime);
        return demoHyperTunnel(uv, uTime);
    }

    vec2 mediaUv;
    if (!mapMediaUv(uv, mediaUv)) {
        return vec3(0.0);
    }

    if (uSourceMode == 1) {
        vec2 photoUv = vec2(mediaUv.x, 1.0 - mediaUv.y);
        return texture(uPhotoTex, photoUv).rgb;
    } else {
        vec4 transformed = uVideoMatrix * vec4(mediaUv.x, mediaUv.y, 0.0, 1.0);
        return texture(uVideoTex, clamp(transformed.xy, 0.0, 1.0)).rgb;
    }
}

float computeLuma(vec3 rgb) {
    float rawLuma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    float luma = (rawLuma - 0.5) * uContrast + 0.5 + uBrightness;
    luma = clamp(luma, 0.0, 1.0);
    if (uBrightness <= 0.001) {
        luma *= smoothstep(0.0, 0.018, rawLuma);
    }
    if (uInvert > 0.5) {
        luma = 1.0 - luma;
    }
    return luma;
}

// Sample crisp glyph from 8x8 atlas texture with adjustable stroke weight
float sampleGlyphAtlas(int charIndex, vec2 cellLocalUv) {
    int maxSafe = max(int(uCharCount) - 1, 0);
    int idx = clamp(charIndex, 0, maxSafe);
    int col = idx - (idx / 8) * 8;
    int row = idx / 8;

    vec2 safeUv = clamp(cellLocalUv, vec2(0.02), vec2(0.98));
    vec2 atlasUv = vec2(
        (float(col) + safeUv.x) / 8.0,
        (float(row) + (1.0 - safeUv.y)) / 8.0
    );
    float raw = texture(uGlyphAtlas, atlasUv).r;
    float weightNorm = clamp((uStrokeWeight - 0.5) / 1.5, 0.0, 1.0);
    float lowEdge = mix(0.16, 0.02, weightNorm);
    float highEdge = mix(0.76, 0.34, weightNorm);
    return smoothstep(lowEdge, highEdge, raw);
}

void main() {
    // Optional CRT barrel curvature
    vec2 screenUv = vUv;
    float bezelMask = 1.0;
    if (uCrtCurvature > 0.01) {
        vec2 dc = screenUv - 0.5;
        float r2 = dot(dc, dc);
        screenUv = 0.5 + dc * (1.0 + uCrtCurvature * 0.38 * r2);
        vec2 edge = smoothstep(vec2(0.0), vec2(0.012), screenUv) *
                    smoothstep(vec2(1.0), vec2(0.988), screenUv);
        bezelMask = edge.x * edge.y;
        if (bezelMask <= 0.001) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    }

    float charAspect = 0.58;
    float cols = max(uColumns, 16.0);
    float rows = max(floor(cols * (uResolution.y / max(uResolution.x, 1.0)) * charAspect), 12.0);
    vec2 gridSize = vec2(cols, rows);

    vec2 cellIndex = floor(screenUv * gridSize);
    vec2 cellCenterUv = (cellIndex + 0.5) / gridSize;
    vec2 cellLocalUv = fract(screenUv * gridSize);

    // 2x2 sub-cell box filter for clean anti-aliased luminance
    vec2 stepUv = 0.25 / gridSize;
    vec3 c0 = sampleSource(cellCenterUv + vec2(-stepUv.x, -stepUv.y));
    vec3 c1 = sampleSource(cellCenterUv + vec2( stepUv.x, -stepUv.y));
    vec3 c2 = sampleSource(cellCenterUv + vec2(-stepUv.x,  stepUv.y));
    vec3 c3 = sampleSource(cellCenterUv + vec2( stepUv.x,  stepUv.y));
    vec3 srcColor = (c0 + c1 + c2 + c3) * 0.25;

    // Optional Chromatic Aberration (RGB channel shift)
    float chromaShift = uChromatic * 0.014;
    if (chromaShift > 0.0005) {
        vec2 shift = vec2(chromaShift, chromaShift * 0.25);
        float rChan = sampleSource(cellCenterUv + shift).r;
        float bChan = sampleSource(cellCenterUv - shift).b;
        srcColor = vec3(mix(srcColor.r, rChan, 0.85), srcColor.g, mix(srcColor.b, bChan, 0.85));
    }

    float luma = computeLuma(srcColor);

    // Optional Sobel Edge Detection boost
    vec2 oneCell = 1.0 / gridSize;
    float lR = 0.0, lL = 0.0, lU = 0.0, lD = 0.0;
    if (uEdgeBoost > 0.01 || uGlow > 0.01) {
        lR = computeLuma(sampleSource(cellCenterUv + vec2( oneCell.x, 0.0)));
        lL = computeLuma(sampleSource(cellCenterUv + vec2(-oneCell.x, 0.0)));
        lU = computeLuma(sampleSource(cellCenterUv + vec2(0.0,  oneCell.y)));
        lD = computeLuma(sampleSource(cellCenterUv + vec2(0.0, -oneCell.y)));
    }
    if (uEdgeBoost > 0.01) {
        float edgeMag = length(vec2(lR - lL, lU - lD));
        luma = clamp(mix(luma, max(luma * 0.35, edgeMag * 1.45), uEdgeBoost), 0.0, 1.0);
    }

    // Optional Interactive Touch Shockwave Ripple
    float touchHighlight = 0.0;
    if (uTouchAge >= 0.0 && uTouchAge < 1.6) {
        float aspect = uResolution.x / max(uResolution.y, 1.0);
        vec2 delta = (cellCenterUv - uTouchPos) * vec2(aspect, 1.0);
        float d = length(delta);
        float radius = uTouchAge * 0.95;
        float fade = exp(-uTouchAge * 2.1);
        float ring = exp(-pow((d - radius) * 16.0, 2.0)) * fade;
        touchHighlight = ring;
        luma = clamp(luma + ring * 0.55, 0.0, 1.0);
    }

    // Map luminance [0..1] to glyph index [0..uCharCount-1]
    int maxIdx = max(int(uCharCount) - 1, 1);
    int glyphIdx = int(clamp(floor(luma * float(maxIdx) + 0.5), 0.0, float(maxIdx)));

    // Optional Matrix Rain Modulation
    float rainBoost = 1.0;
    if (uMatrixRain != 0) {
        float phase = hash21(vec2(cellIndex.x, 19.0));
        float speed = 0.28 + phase * 0.46;
        float headPos = fract(uTime * speed + phase * 3.7);
        float normY = 1.0 - (cellIndex.y / rows);
        float trailDist = fract(headPos - normY);
        float trail = smoothstep(0.62, 0.0, trailDist);
        rainBoost = mix(0.28, 1.25, trail);
        int cycleOffset = int(floor(uTime * (4.0 + phase * 4.5) + cellIndex.y)) % max(maxIdx, 1);
        if (luma > 0.05) {
            glyphIdx = 1 + ((glyphIdx + cycleOffset) % max(maxIdx, 1));
        } else if (trail > 0.72) {
            // Subtle ambient matrix drops in dark space
            glyphIdx = 1 + (cycleOffset % max(maxIdx, 1));
            luma = max(luma, trail * 0.25);
        } else {
            glyphIdx = 0;
        }
    }

    float glyphMask = sampleGlyphAtlas(glyphIdx, cellLocalUv) * clamp(rainBoost, 0.0, 1.0);

    // Color mode blending
    vec3 fg;
    if (uColorMode == 1) {
        // Original source colors (preserving chroma cleanly)
        vec3 baseCol = (uInvert > 0.5) ? (vec3(1.0) - srcColor) : srcColor;
        float maxC = max(max(baseCol.r, baseCol.g), max(baseCol.b, 0.001));
        vec3 chroma = (luma > 0.005) ? (baseCol / maxC) : vec3(1.0);
        fg = chroma * mix(0.58, 1.0, luma);
    } else if (uColorMode == 2 || uColorMode == 3) {
        // Duotone / Material You tonal ramp
        fg = mix(uBgColor, uFgColor, clamp(0.32 + luma * 0.78, 0.0, 1.0));
    } else {
        // Monochrome high-contrast terminal look
        fg = uFgColor * clamp(0.45 + luma * 0.65, 0.0, 1.0);
    }

    // Apply chromatic fringe tint on bright glyphs even in Monochrome/Duotone
    if (uChromatic > 0.01) {
        float rMask = sampleGlyphAtlas(glyphIdx, cellLocalUv + vec2(uChromatic * 0.14, 0.0));
        float bMask = sampleGlyphAtlas(glyphIdx, cellLocalUv - vec2(uChromatic * 0.14, 0.0));
        vec3 fringe = vec3(rMask, glyphMask, bMask) * fg;
        fg = mix(fg, fringe, uChromatic * 0.75);
    }

    if (touchHighlight > 0.01) {
        fg = mix(fg, vec3(1.0), touchHighlight * 0.55);
    }

    vec3 color = mix(uBgColor, fg, glyphMask);

    // Optional soft phosphor glow (4-neighbor cell bloom)
    if (uGlow > 0.01) {
        float nLuma = (lR + lL + lU + lD) * 0.25;
        vec3 glowTint = (uColorMode == 1) ? srcColor : uFgColor;
        color += glowTint * nLuma * uGlow * (0.30 + 0.70 * glyphMask) * 0.50;
    }

    // Optional CRT scanlines
    if (uScanlines > 0.01) {
        float scan = 0.5 + 0.5 * sin(gl_FragCoord.y * 1.75);
        color *= mix(1.0, 0.62 + 0.38 * scan, uScanlines);
    }

    // Subtle CRT vignette scaled by curvature
    if (uCrtCurvature > 0.01) {
        vec2 vig = screenUv - 0.5;
        float vignette = 1.0 - dot(vig, vig) * (0.45 + 0.75 * uCrtCurvature);
        color *= clamp(vignette, 0.0, 1.0) * bezelMask;
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
