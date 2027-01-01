package com.example.engine

import android.opengl.GLES30
import android.util.Log

object StudioShaders {

    const val SHADOW_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uLightMVP;
void main() {
    gl_Position = uLightMVP * vec4(aPosition, 1.0);
}
"""

    const val SHADOW_FRAGMENT = """#version 300 es
precision mediump float;
void main() {
    // Depth written automatically
}
"""

    const val LIT_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;

uniform mat4 uModel;
uniform mat4 uMVP;
uniform mat3 uNormalMatrix;
uniform mat4 uLightMVP;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vTexCoord;
out vec4 vLightSpacePos;

void main() {
    vec4 worldPos = uModel * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;
    vNormal = normalize(uNormalMatrix * aNormal);
    vTexCoord = aTexCoord;
    vLightSpacePos = uLightMVP * worldPos;
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val LIT_FRAGMENT = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vTexCoord;
in vec4 vLightSpacePos;

uniform vec4 uBaseColor;
uniform int uUseTexture;
uniform sampler2D uTexture;
uniform sampler2D uShadowMap;
uniform int uEnableShadows;
uniform int uDoubleSided;
uniform int uIsSelected;
uniform int uUnlitImage;
uniform int uPremultiplied;

uniform vec3 uCameraPos;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform float uLightIntensity;
uniform vec3 uAmbientSky;
uniform vec3 uAmbientGround;
uniform int uApplyFog;
uniform float uFogDensity;
uniform vec3 uFogColor;

out vec4 fragColor;

float computeShadow(vec4 lightSpacePos, vec3 N, vec3 L) {
    if (uEnableShadows == 0) return 0.0;
    vec3 projCoords = lightSpacePos.xyz / lightSpacePos.w;
    projCoords = projCoords * 0.5 + 0.5;
    if (projCoords.z > 1.0 || projCoords.x < 0.0 || projCoords.x > 1.0 || projCoords.y < 0.0 || projCoords.y > 1.0) {
        return 0.0;
    }
    float bias = max(0.0025 * (1.0 - dot(N, L)), 0.0008);
    vec2 texelSize = 1.0 / vec2(textureSize(uShadowMap, 0));
    float shadow = 0.0;
    for (int x = -1; x <= 1; ++x) {
        for (int y = -1; y <= 1; ++y) {
            float pcfDepth = texture(uShadowMap, projCoords.xy + vec2(x, y) * texelSize).r;
            shadow += (projCoords.z - bias > pcfDepth) ? 1.0 : 0.0;
        }
    }
    return shadow / 9.0;
}

float computeSceneFog(float dist) {
    if (uApplyFog == 0 || uFogDensity <= 0.002) return 0.0;
    float rate = 0.003 + 0.068 * uFogDensity * uFogDensity;
    float startDist = mix(14.0, 2.2, uFogDensity);
    float d = max(0.0, dist - startDist);
    return clamp(1.0 - exp(-pow(d * rate, 1.28)), 0.0, 0.96);
}

void main() {
    vec4 texel = vec4(1.0);
    vec3 straightTexRgb = vec3(1.0);
    if (uUseTexture == 1) {
        texel = texture(uTexture, vTexCoord);
        if (texel.a < 0.004) discard;
        straightTexRgb = (uPremultiplied == 1)
            ? (texel.rgb / max(texel.a, 0.001))
            : texel.rgb;
    }

    vec3 albedo = uBaseColor.rgb * straightTexRgb;
    vec3 N = normalize(vNormal);
    if (uDoubleSided == 1 && !gl_FrontFacing) {
        N = -N;
    }

    vec3 L = normalize(uLightDir);
    vec3 toCam = uCameraPos - vWorldPos;
    float camDist = length(toCam);
    vec3 V = toCam / max(camDist, 0.0001);

    // 2D image planes retain crisp faithful colors under studio lighting
    if (uUnlitImage == 1) {
        float lightMix = clamp(0.75 + 0.25 * uLightIntensity, 0.65, 1.35);
        vec3 color = albedo * mix(vec3(1.0), uLightColor, 0.20) * lightMix;
        if (uIsSelected == 1) {
            float edge = 1.0 - abs(dot(N, V));
            color = mix(color, vec3(0.95, 0.95, 0.96), clamp(edge * 0.35, 0.0, 0.25));
        }
        float fogAmt = computeSceneFog(camDist);
        color = mix(color, uFogColor, fogAmt);
        float outAlpha = texel.a * uBaseColor.a;
        fragColor = (uPremultiplied == 1)
            ? vec4(color * outAlpha, outAlpha)
            : vec4(color, outAlpha);
        return;
    }

    // Hemisphere ambient
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo * 0.62;

    // Key directional light
    float ndotl = max(dot(N, L), 0.0);
    vec3 H = normalize(L + V);
    float spec = pow(max(dot(N, H), 0.0), 42.0) * 0.26;
    float shadow = computeShadow(vLightSpacePos, N, L);

    vec3 key = (albedo * ndotl + vec3(spec) * step(0.01, ndotl)) * uLightColor * uLightIntensity * (1.0 - shadow * 0.72);

    // Subtle fill light from opposite direction scaled by sky ambiance
    vec3 fillDir = normalize(vec3(-L.x * 0.8, 0.35, -L.z * 0.8));
    float fillDiff = max(dot(N, fillDir), 0.0) * 0.24;
    vec3 fill = albedo * mix(vec3(0.76, 0.83, 0.96), uAmbientSky * 1.15, 0.45) * fillDiff;

    // Subtle rim light
    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2) * 0.14;
    vec3 color = ambient + key + fill + vec3(rim) * uLightColor;

    if (uIsSelected == 1) {
        float selRim = pow(1.0 - max(dot(N, V), 0.0), 2.4);
        color = mix(color, vec3(0.95, 0.95, 0.96), clamp(selRim * 0.55 + 0.06, 0.0, 0.62));
    }

    // Tone mapping & gamma polish
    color = color / (color + vec3(0.85));
    color = pow(max(color, vec3(0.0)), vec3(1.0 / 1.15));

    float fogAmt = computeSceneFog(camDist);
    color = mix(color, uFogColor, fogAmt);

    float outAlpha = texel.a * uBaseColor.a;
    fragColor = (uPremultiplied == 1)
        ? vec4(color * outAlpha, outAlpha)
        : vec4(color, outAlpha);
}
"""

    const val GRID_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uMVP;
out vec3 vWorldPos;
void main() {
    vWorldPos = aPosition;
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val GRID_FRAGMENT = """#version 300 es
precision highp float;
in vec3 vWorldPos;
uniform vec3 uCameraPos;
out vec4 fragColor;

float gridLine(vec2 coord, float scale, float width) {
    vec2 p = coord / scale;
    vec2 grid = abs(fract(p - 0.5) - 0.5) / fwidth(p);
    float line = min(grid.x, grid.y);
    return 1.0 - min(line / width, 1.0);
}

void main() {
    vec2 coord = vWorldPos.xz;
    float dist = length(coord - uCameraPos.xz);
    float fade = 1.0 - smoothstep(18.0, 56.0, dist);
    if (fade <= 0.002) discard;

    float fine = gridLine(coord, 0.5, 1.1) * 0.55;
    float major = gridLine(coord, 2.0, 1.3) * 0.90;

    // Reference grid_line #2B2F42
    vec3 lineColor = vec3(0.24, 0.26, 0.36);
    float alpha = max(fine, major);

    // Subtle X (#E5484D) and Z (#4F7DF3) world axes
    float axisW = 0.022;
    float fwX = fwidth(coord.x) * 1.4;
    float fwZ = fwidth(coord.y) * 1.4;
    float zAxis = 1.0 - smoothstep(0.0, max(axisW, fwX), abs(coord.x));
    float xAxis = 1.0 - smoothstep(0.0, max(axisW, fwZ), abs(coord.y));

    if (xAxis > 0.05) {
        lineColor = mix(lineColor, vec3(0.898, 0.282, 0.302), xAxis * 0.48);
        alpha = max(alpha, xAxis * 0.42);
    }
    if (zAxis > 0.05) {
        lineColor = mix(lineColor, vec3(0.310, 0.490, 0.953), zAxis * 0.48);
        alpha = max(alpha, zAxis * 0.42);
    }

    fragColor = vec4(lineColor, alpha * fade);
}
"""

    const val SKY_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uMVP;
out vec3 vDir;
void main() {
    vDir = normalize(aPosition - vec3(0.0, 0.5, 0.0));
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val SKY_FRAGMENT = """#version 300 es
precision highp float;
in vec3 vDir;
uniform vec3 uSunDir;
uniform int uSkyboxMode;
uniform float uFogDensity;
uniform vec3 uFogColor;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbmClouds(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; ++i) {
        v += amp * noise2D(p);
        p = rot * p * 2.04 + vec2(13.7, 9.2);
        amp *= 0.5;
    }
    return v;
}

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise3D(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);
    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float fbm3D(vec3 p) {
    float v = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 4; ++i) {
        v += amp * noise3D(p);
        p = p * 2.07 + vec3(11.3, 7.1, 17.9);
        amp *= 0.5;
    }
    return v;
}

// 100% seamless 3D sphere starfield (zero UV seam / zero polar pinch)
vec3 starField3D(vec3 dir, float scale, float threshold, float size) {
    vec3 p = dir * scale;
    vec3 cell = floor(p);
    vec3 local = fract(p);
    float rnd = hash31(cell);
    if (rnd < threshold) return vec3(0.0);
    vec3 offs = 0.22 + 0.56 * hash33(cell + vec3(5.1, 13.7, 29.3));
    float d = length(local - offs);
    float core = smoothstep(size, size * 0.12, d);
    float halo = exp(-d * d / max(size * size * 2.4, 0.0001)) * 0.35;
    float bright = smoothstep(threshold, 1.0, rnd);
    float tintRnd = hash31(cell + vec3(41.2, 19.8, 3.4));
    vec3 tint = mix(vec3(0.76, 0.86, 1.0), vec3(1.0, 0.90, 0.74), tintRnd);
    return tint * (core + halo) * bright;
}

void main() {
    vec3 dir = normalize(vDir);
    vec3 sunD = normalize(uSunDir);
    float h = clamp(dir.y, 0.0, 1.0);
    vec3 sky;

    if (uSkyboxMode == 1) {
        // Sunset skybox
        vec3 horizon = vec3(0.96, 0.54, 0.28);
        vec3 midSky = vec3(0.55, 0.25, 0.42);
        vec3 zenith = vec3(0.11, 0.12, 0.28);
        sky = mix(horizon, midSky, pow(h, 0.48));
        sky = mix(sky, zenith, pow(h, 1.10));

        vec3 sunsetSun = normalize(vec3(sunD.x, 0.14, sunD.z));
        float sunAmt = max(dot(dir, sunsetSun), 0.0);
        sky += vec3(1.0, 0.55, 0.22) * pow(sunAmt, 5.0) * 0.34;
        sky += vec3(1.0, 0.78, 0.46) * pow(sunAmt, 44.0) * 0.52;
        sky += vec3(1.0, 0.94, 0.80) * smoothstep(0.9965, 0.9992, sunAmt);

        if (dir.y > 0.01) {
            vec2 cloudUv = dir.xz / (dir.y + 0.18) * 0.82;
            float n = fbmClouds(cloudUv + vec2(4.1, -2.2));
            float cloudMask = smoothstep(0.47, 0.78, n) * smoothstep(0.01, 0.22, dir.y);
            float rimGlow = pow(sunAmt, 4.0) * 0.65 + (1.0 - h) * 0.35;
            vec3 cloudCol = mix(vec3(0.28, 0.20, 0.34), vec3(0.99, 0.64, 0.38), clamp(rimGlow, 0.0, 1.0));
            sky = mix(sky, cloudCol, cloudMask * 0.76);
        }
    } else if (uSkyboxMode == 2) {
        // Overcast misty skybox
        vec3 horizon = vec3(0.68, 0.73, 0.77);
        vec3 midSky = vec3(0.50, 0.56, 0.62);
        vec3 zenith = vec3(0.32, 0.37, 0.44);
        sky = mix(horizon, midSky, pow(h, 0.52));
        sky = mix(sky, zenith, pow(h, 1.25));

        if (dir.y > 0.0) {
            vec2 cloudUv = dir.xz / (dir.y + 0.22) * 0.68;
            float n1 = fbmClouds(cloudUv + vec2(1.1, 6.2));
            float n2 = fbmClouds(cloudUv * 2.1 - vec2(5.4, 2.7));
            float sheet = clamp(n1 * 0.68 + n2 * 0.32, 0.0, 1.0);
            vec3 cloudDark = vec3(0.38, 0.43, 0.49);
            vec3 cloudLight = vec3(0.76, 0.80, 0.83);
            vec3 cloudCol = mix(cloudDark, cloudLight, smoothstep(0.28, 0.76, sheet));
            sky = mix(sky, cloudCol, smoothstep(0.0, 0.20, dir.y) * 0.82);
        }
        float sunAmt = max(dot(dir, sunD), 0.0);
        sky += vec3(0.88, 0.90, 0.92) * pow(sunAmt, 14.0) * 0.14;
    } else if (uSkyboxMode == 3) {
        // Ultra-detailed, 100% seamless 3D Midnight Cosmos skybox (zero UV seams or cutouts)
        vec3 horizon = vec3(0.075, 0.125, 0.22);
        vec3 midSky = vec3(0.024, 0.045, 0.105);
        vec3 zenith = vec3(0.008, 0.015, 0.042);
        sky = mix(horizon, midSky, pow(h, 0.44));
        sky = mix(sky, zenith, pow(h, 1.02));

        // Seamless tilted Milky Way galactic band + soft cosmic dust nebula
        vec3 galAxis = normalize(vec3(0.58, 0.46, 0.67));
        float galDist = abs(dot(dir, galAxis));
        float galBand = exp(-galDist * galDist * 14.0) * smoothstep(0.0, 0.25, dir.y);
        float nebA = fbm3D(dir * 3.8 + vec3(1.7, -2.3, 4.1));
        float nebB = fbm3D(dir * 7.6 - vec3(4.2, 1.9, -2.8));
        float dustLane = smoothstep(0.36, 0.68, nebB);
        vec3 milkyCol = mix(vec3(0.07, 0.11, 0.22), vec3(0.19, 0.25, 0.42), nebA);
        milkyCol = mix(milkyCol, vec3(0.28, 0.20, 0.36), smoothstep(0.58, 0.86, nebA) * 0.45);
        sky += milkyCol * galBand * (1.0 - dustLane * 0.48) * 0.58;

        // Realistic spherically shaded moon with lunar maria, subtle craters, terminator & soft halo
        vec3 moonDir = normalize(vec3(0.45, 0.42, -0.78));
        float moonAmt = max(dot(dir, moonDir), 0.0);
        // Atmospheric lunar scattering halo (multi-band soft falloff, zero cutout)
        sky += vec3(0.14, 0.24, 0.44) * pow(moonAmt, 8.0) * 0.24;
        sky += vec3(0.32, 0.48, 0.72) * pow(moonAmt, 36.0) * 0.28;
        sky += vec3(0.62, 0.74, 0.90) * pow(moonAmt, 160.0) * 0.34;
        sky += vec3(0.84, 0.90, 0.98) * pow(moonAmt, 680.0) * 0.28;
        float moonRadius = 0.044;
        vec3 moonTangent = normalize(cross(vec3(0.0, 1.0, 0.0), moonDir));
        vec3 moonBitangent = cross(moonDir, moonTangent);
        vec3 delta = dir - moonDir * dot(dir, moonDir);
        vec2 mUv = vec2(dot(delta, moonTangent), dot(delta, moonBitangent)) / moonRadius;
        float mR2 = dot(mUv, mUv);
        float moonDisc = 1.0 - smoothstep(0.92, 1.0, sqrt(mR2));
        if (moonDisc > 0.001 && dot(dir, moonDir) > 0.0) {
            float mZ = sqrt(max(0.0, 1.0 - mR2));
            vec3 sphereN = normalize(vec3(mUv.x, mUv.y, mZ));
            // Gentle waxing gibbous sunlight angle for lifelike spherical depth
            vec3 moonSun = normalize(vec3(0.58, 0.22, 0.78));
            float phase = smoothstep(-0.08, 0.85, dot(sphereN, moonSun));
            float limb = pow(mZ, 0.35);
            float maria = fbm3D(sphereN * 3.6 + vec3(1.2, 4.7, -2.3));
            float detail = fbm3D(sphereN * 14.0 - vec3(3.1, 0.9, 5.2));
            vec3 darkMare = vec3(0.46, 0.50, 0.57);
            vec3 brightHighland = vec3(0.93, 0.94, 0.96);
            vec3 albedo = mix(darkMare, brightHighland, smoothstep(0.36, 0.68, maria) * 0.72 + detail * 0.28);
            vec3 earthshine = vec3(0.07, 0.10, 0.16);
            vec3 moonCol = mix(earthshine, albedo * (0.45 + 0.65 * phase), phase) * (0.72 + 0.28 * limb);
            sky = mix(sky, moonCol, moonDisc);
        }

        // Multi-layer seamless 3D starfield (zero seam across 360°)
        if (dir.y > 0.01) {
            float starFade = smoothstep(0.01, 0.22, dir.y);
            vec3 starsFar = starField3D(dir, 58.0, 0.86, 0.20) * 0.55;
            vec3 starsMid = starField3D(dir + vec3(0.13, 0.07, -0.11), 34.0, 0.90, 0.16) * 0.95;
            vec3 starsBright = starField3D(dir - vec3(0.09, 0.17, 0.14), 19.0, 0.935, 0.14) * 1.45;
            vec3 milStars = starField3D(dir, 74.0, 0.80, 0.19) * galBand * 0.75;
            sky += (starsFar + starsMid + starsBright + milStars) * starFade;

            // Soft moonlight-rimmed 3D night clouds (seamless everywhere)
            float cNoise = fbm3D(vec3(dir.x * 3.1, dir.y * 5.2, dir.z * 3.1) + vec3(-2.1, 0.4, 3.7));
            float cloudMask = smoothstep(0.54, 0.82, cNoise) * smoothstep(0.02, 0.26, dir.y) * (1.0 - moonDisc * 0.6);
            vec3 nightCloud = mix(vec3(0.03, 0.05, 0.11), vec3(0.18, 0.26, 0.42), pow(moonAmt, 3.5) * 0.9 + 0.1);
            sky = mix(sky, nightCloud, cloudMask * 0.62);
        }
    } else {
        // Daylight crisp skybox
        vec3 horizon = vec3(0.70, 0.84, 0.95);
        vec3 midSky = vec3(0.36, 0.62, 0.88);
        vec3 zenith = vec3(0.14, 0.38, 0.74);
        sky = mix(horizon, midSky, pow(h, 0.45));
        sky = mix(sky, zenith, pow(h, 1.15));

        float sunAmt = max(dot(dir, sunD), 0.0);
        sky += vec3(1.0, 0.93, 0.78) * pow(sunAmt, 12.0) * 0.22;
        sky += vec3(1.0, 0.96, 0.86) * pow(sunAmt, 96.0) * 0.55;
        sky += vec3(1.0, 0.99, 0.93) * smoothstep(0.9975, 0.9995, sunAmt);

        if (dir.y > 0.02) {
            vec2 cloudUv = dir.xz / (dir.y + 0.16) * 0.85;
            float n = fbmClouds(cloudUv + vec2(2.4, -1.3));
            float cloudMask = smoothstep(0.49, 0.78, n) * smoothstep(0.02, 0.24, dir.y);
            float cloudShade = fbmClouds(cloudUv * 1.4 - sunD.xz * 0.12);
            vec3 cloudCol = mix(vec3(0.80, 0.85, 0.92), vec3(0.99, 0.98, 0.96), clamp(cloudShade * 1.25, 0.0, 1.0));
            cloudCol += vec3(1.0, 0.92, 0.78) * pow(sunAmt, 6.0) * 0.18;
            sky = mix(sky, cloudCol, cloudMask * 0.78);
        }
    }

    // Dynamic horizon fog veil controlled by uFogDensity
    if (dir.y < 0.0) {
        sky = mix(sky, uFogColor, clamp(-dir.y * 5.0 + uFogDensity * 0.5, 0.0, 1.0));
    } else if (uFogDensity > 0.005) {
        float mistBand = smoothstep(0.05 + uFogDensity * 0.52, -0.02, dir.y);
        sky = mix(sky, uFogColor, mistBand * clamp(0.18 + uFogDensity * 0.82, 0.0, 0.96));
    }

    fragColor = vec4(sky, 1.0);
}
"""

    const val NATURAL_GROUND_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uMVP;
uniform mat4 uLightMVP;
out vec3 vWorldPos;
out vec4 vLightSpacePos;
void main() {
    vWorldPos = aPosition;
    vLightSpacePos = uLightMVP * vec4(aPosition, 1.0);
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val NATURAL_GROUND_FRAGMENT = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec4 vLightSpacePos;

uniform sampler2D uShadowMap;
uniform int uEnableShadows;
uniform vec3 uCameraPos;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform float uLightIntensity;
uniform int uSkyboxMode;
uniform float uFogDensity;
uniform vec3 uFogColor;
uniform vec3 uSkyAmbientColor;
uniform int uUseGroundTex;
uniform sampler2D uGroundTex;
uniform int uIsGrassGrid;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbmGrass(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(0.82, 0.57, -0.57, 0.82);
    for (int i = 0; i < 4; ++i) {
        v += a * vnoise(p);
        p = rot * p * 2.13 + vec2(7.3, 11.9);
        a *= 0.5;
    }
    return v;
}

float computeGroundShadow(vec4 lightSpacePos, vec3 N, vec3 L) {
    if (uEnableShadows == 0) return 0.0;
    vec3 projCoords = lightSpacePos.xyz / lightSpacePos.w;
    projCoords = projCoords * 0.5 + 0.5;
    if (projCoords.z > 1.0 || projCoords.x < 0.0 || projCoords.x > 1.0 || projCoords.y < 0.0 || projCoords.y > 1.0) {
        return 0.0;
    }
    float edgeX = min(projCoords.x, 1.0 - projCoords.x);
    float edgeY = min(projCoords.y, 1.0 - projCoords.y);
    float edgeFade = smoothstep(0.0, 0.14, min(edgeX, edgeY));
    if (edgeFade <= 0.001) return 0.0;
    float bias = max(0.0025 * (1.0 - dot(N, L)), 0.0010);
    vec2 texelSize = 1.0 / vec2(textureSize(uShadowMap, 0));
    float shadow = 0.0;
    for (int x = -1; x <= 1; ++x) {
        for (int y = -1; y <= 1; ++y) {
            float pcfDepth = texture(uShadowMap, projCoords.xy + vec2(x, y) * texelSize).r;
            shadow += (projCoords.z - bias > pcfDepth) ? 1.0 : 0.0;
        }
    }
    return (shadow / 9.0) * edgeFade;
}

void main() {
    vec2 xz = vWorldPos.xz;
    float camDist = length(vWorldPos - uCameraPos);

    // Non-repeating domain-warped organic meadow patches (zero grid artifacts)
    vec2 warp = vec2(fbmGrass(xz * 0.08), fbmGrass(xz * 0.08 + vec2(17.1, 31.4)));
    float macroPatch = fbmGrass(xz * 0.14 + warp * 1.4);
    float mediumClump = fbmGrass(xz * 1.35 + warp * 0.6);

    // Distance-attenuated fine organic grass blades to avoid far shimmering
    float bladeFade = 1.0 - smoothstep(4.0, 26.0, camDist);
    float fineBladesA = vnoise(vec2(xz.x * 16.0 + xz.y * 4.5, xz.y * 19.0 - xz.x * 3.0));
    float fineBladesB = vnoise(vec2(xz.x * 29.0 - xz.y * 7.0, xz.y * 24.0 + xz.x * 6.0));
    float bladeTex = mix(0.5, fineBladesA * 0.6 + fineBladesB * 0.4, bladeFade);

    // Natural meadow palette: lush emerald, sunlit turf, mossy hollow, earthy soil hint
    vec3 deepMoss = vec3(0.11, 0.25, 0.08);
    vec3 meadowGreen = vec3(0.20, 0.39, 0.13);
    vec3 sunlitTurf = vec3(0.32, 0.51, 0.17);
    vec3 warmSoilHint = vec3(0.24, 0.23, 0.13);

    vec3 albedo = mix(deepMoss, meadowGreen, smoothstep(0.25, 0.72, macroPatch));
    albedo = mix(albedo, sunlitTurf, smoothstep(0.45, 0.85, mediumClump * 0.65 + bladeTex * 0.35));
    albedo = mix(albedo, warmSoilHint, smoothstep(0.76, 0.94, 1.0 - macroPatch) * 0.38);

    if (uUseGroundTex == 1) {
        if (uIsGrassGrid == 1) {
            // Crisp diagonal checkerboard grass lawn (Clash-style meadow grid)
            vec2 gridUv = xz * 0.22;
            vec3 gridTex = texture(uGroundTex, gridUv).rgb;
            albedo = mix(gridTex, gridTex * (0.94 + 0.12 * bladeTex), 0.35 * bladeFade);
        } else {
            // Dual-scale rotated blend of AI natural grass texture to eliminate visible tiling
            vec2 uvA = xz * 0.26;
            mat2 rotB = mat2(0.80, -0.60, 0.60, 0.80);
            vec2 uvB = (rotB * xz) * 0.085 + vec2(0.37, 0.61);
            vec3 texA = texture(uGroundTex, uvA).rgb;
            vec3 texB = texture(uGroundTex, uvB).rgb;
            vec3 blendedTex = mix(texA, texB, smoothstep(0.28, 0.72, macroPatch) * 0.48);
            albedo = mix(blendedTex, blendedTex * vec3(0.95, 1.03, 0.93), smoothstep(0.45, 0.85, mediumClump) * 0.32);
        }
    }

    // Subtle grass-tuft micro normal variation for organic sunlit depth
    float nx = (mediumClump - 0.5) * 0.18 + (bladeTex - 0.5) * 0.16 * bladeFade;
    float nz = (macroPatch - 0.5) * 0.18 + (fineBladesB - 0.5) * 0.16 * bladeFade;
    vec3 N = normalize(vec3(nx, 1.0, nz));
    vec3 L = normalize(uLightDir);
    vec3 V = normalize(uCameraPos - vWorldPos);

    float ndotl = max(dot(N, L), 0.0);
    float shadow = computeGroundShadow(vLightSpacePos, vec3(0.0, 1.0, 0.0), L);

    // Match light intensity & atmosphere to active skybox
    vec3 envDirectTint = uLightColor;
    float envIntensityScale = 1.0;
    if (uSkyboxMode == 1) {
        envDirectTint = mix(uLightColor, vec3(1.0, 0.68, 0.38), 0.65);
        envIntensityScale = 0.92;
    } else if (uSkyboxMode == 2) {
        envDirectTint = mix(uLightColor, vec3(0.84, 0.88, 0.92), 0.55);
        envIntensityScale = 0.76;
    } else if (uSkyboxMode == 3) {
        envDirectTint = mix(uLightColor, vec3(0.46, 0.62, 0.90), 0.75);
        envIntensityScale = 0.42;
    }

    vec3 skyAmbient = uSkyAmbientColor * albedo * 0.62;
    vec3 sunDirect = albedo * ndotl * envDirectTint * (uLightIntensity * envIntensityScale) * (1.0 - shadow * 0.72);

    float sheen = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.09 * (1.0 - shadow);
    vec3 litGround = skyAmbient + sunDirect + uSkyAmbientColor * 0.45 * sheen;

    // Tone mapping
    litGround = litGround / (litGround + vec3(0.85));
    litGround = pow(max(litGround, vec3(0.0)), vec3(1.0 / 1.15));

    // Cohesive adjustable atmospheric distance fog + outer horizon blend
    float farHorizon = smoothstep(55.0, 128.0, camDist);
    float fogFactor = farHorizon;
    if (uFogDensity > 0.002) {
        float rate = 0.0035 + 0.070 * uFogDensity * uFogDensity;
        float startDist = mix(14.0, 2.2, uFogDensity);
        float d = max(0.0, camDist - startDist);
        float dynFog = clamp(1.0 - exp(-pow(d * rate, 1.28)), 0.0, 0.98);
        fogFactor = max(farHorizon, dynFog);
    }

    vec3 finalCol = mix(litGround, uFogColor, fogFactor);
    fragColor = vec4(finalCol, 1.0);
}
"""

    const val GIZMO_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uMVP;
void main() {
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val GIZMO_FRAGMENT = """#version 300 es
precision mediump float;
uniform vec4 uColor;
out vec4 fragColor;
void main() {
    fragColor = uColor;
}
"""

    const val SPACE_BG_VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.9999, 1.0);
}
"""

    const val SPACE_BG_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
void main() {
    // space_bg_top (#121214), space_bg (#131316), space_bg_bottom (#141418)
    vec3 colTop = vec3(0.0706, 0.0706, 0.0784);
    vec3 colMid = vec3(0.0745, 0.0745, 0.0863);
    vec3 colBot = vec3(0.0784, 0.0784, 0.0941);

    float y = clamp(vUv.y, 0.0, 1.0);
    vec3 baseCol = (y > 0.5)
        ? mix(colMid, colTop, (y - 0.5) * 2.0)
        : mix(colBot, colMid, y * 2.0);

    // space_vignette_start (#00000000) -> space_vignette_end (#33000000, alpha 0.20)
    vec2 centered = (vUv - vec2(0.5)) * vec2(1.12, 1.04);
    float dist = length(centered);
    float vignette = smoothstep(0.24, 0.90, dist) * 0.20;
    vec3 finalCol = mix(baseCol, vec3(0.0), vignette);

    fragColor = vec4(finalCol, 1.0);
}
"""

    const val DOF_BOKEH_VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    const val DOF_BOKEH_FRAGMENT = """#version 300 es
precision highp float;

in vec2 vUv;

uniform sampler2D uSceneColor;
uniform sampler2D uSceneDepth;
uniform vec2 uResolution;
uniform float uNear;
uniform float uFar;
uniform float uFocusDist;
uniform float uApertureStrength;
uniform float uMaxBlurPx;

out vec4 fragColor;

float linearizeDepth(float rawDepth) {
    if (rawDepth >= 0.99985) return uFar;
    float zNdc = rawDepth * 2.0 - 1.0;
    return (2.0 * uNear * uFar) / max(0.0001, (uFar + uNear - zNdc * (uFar - uNear)));
}

float computeCoc(float linDepth) {
    float focalBand = max(0.25, uFocusDist * 0.06);
    float diff = max(0.0, abs(linDepth - uFocusDist) - focalBand);
    float relDiff = diff / max(0.8, linDepth);
    return clamp(relDiff * uApertureStrength, 0.0, 1.0);
}

void main() {
    vec4 centerCol = texture(uSceneColor, vUv);
    float centerRawDepth = texture(uSceneDepth, vUv).r;
    float centerDepth = linearizeDepth(centerRawDepth);
    float centerCoc = computeCoc(centerDepth);

    float blurRadiusPx = centerCoc * uMaxBlurPx;
    if (blurRadiusPx < 0.35) {
        fragColor = centerCol;
        return;
    }

    vec2 pxToUv = 1.0 / max(uResolution, vec2(1.0));
    vec3 accColor = centerCol.rgb;
    float accWeight = 1.0;

    // 16-tap golden-angle Vogel disk for smooth circular bokeh with highlight bloom
    const int TAPS = 16;
    const float GOLDEN_ANGLE = 2.39996323;
    for (int i = 0; i < TAPS; ++i) {
        float fi = float(i);
        float r = sqrt((fi + 0.5) / float(TAPS));
        float theta = fi * GOLDEN_ANGLE;
        vec2 offset = vec2(cos(theta), sin(theta)) * (r * blurRadiusPx) * pxToUv;
        vec2 sUv = clamp(vUv + offset, vec2(0.001), vec2(0.999));

        vec3 sCol = texture(uSceneColor, sUv).rgb;
        float sDepth = linearizeDepth(texture(uSceneDepth, sUv).r);
        float sCoc = computeCoc(sDepth);

        // Prevent sharp background objects from bleeding hard seams while allowing foreground defocus
        float depthWeight = (sDepth >= centerDepth) ? 1.0 : clamp(sCoc / max(centerCoc, 0.05), 0.25, 1.0);
        float luma = dot(sCol, vec3(0.299, 0.587, 0.114));
        float highlightBoost = 1.0 + pow(max(luma - 0.50, 0.0), 2.0) * 3.2 * centerCoc;
        float w = depthWeight * highlightBoost;

        accColor += sCol * w;
        accWeight += w;
    }

    vec3 bokehCol = accColor / max(accWeight, 0.0001);
    float blend = smoothstep(0.02, 0.14, centerCoc);
    vec3 finalRgb = mix(centerCol.rgb, bokehCol, blend);
    fragColor = vec4(finalRgb, centerCol.a);
}
"""


    const val SHADOW_BLUR_VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    const val SHADOW_BLUR_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uSource;
uniform vec2 uDirection;     // (1/size, 0) for H-pass, (0, 1/size) for V-pass
uniform float uSigma;        // Gaussian sigma in texels (0.0 -> sharp copy, 14.0 -> buttery soft)
uniform float uPad;          // Padding fraction for source extraction (e.g. 0.22 on H-pass, 0.0 on V-pass)
uniform int uExtractAlpha;   // 1 on H-pass (remap padded UV into source [0..1]), 0 on V-pass
out vec4 fragColor;

float fetchAlpha(vec2 uv) {
    if (uExtractAlpha == 1) {
        // Map padded [0..1] FBO coordinates into original source texture [0..1]
        vec2 srcUv = (uv - vec2(uPad)) / max(1.0 - 2.0 * uPad, 0.01);
        if (srcUv.x < 0.0 || srcUv.x > 1.0 || srcUv.y < 0.0 || srcUv.y > 1.0) return 0.0;
        return texture(uSource, srcUv).a;
    }
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return 0.0;
    return texture(uSource, uv).a;
}

void main() {
    if (uSigma < 0.35) {
        float a = fetchAlpha(vUv);
        fragColor = vec4(0.0, 0.0, 0.0, a);
        return;
    }
    // True 33-tap 1D separable Gaussian convolution (H + V = 1,089-tap equivalent smooth 2D blur!)
    float sum = fetchAlpha(vUv);
    float wSum = 1.0;
    float invTwoSigmaSq = 1.0 / (2.0 * uSigma * uSigma);
    float stepScale = max(1.0, uSigma / 6.5);
    for (int i = 1; i <= 16; i++) {
        float dist = float(i) * stepScale;
        float w = exp(-(dist * dist) * invTwoSigmaSq);
        vec2 off = uDirection * dist;
        sum += fetchAlpha(vUv + off) * w;
        sum += fetchAlpha(vUv - off) * w;
        wSum += 2.0 * w;
    }
    fragColor = vec4(0.0, 0.0, 0.0, clamp(sum / wSum, 0.0, 1.0));
}
"""

    const val THREE_D_SHADOW_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 2) in vec2 aTexCoord;
uniform mat4 uMVP;
uniform vec2 uUvScale;
uniform vec2 uUvOffset;
out vec2 vTexCoord;
void main() {
    vTexCoord = aTexCoord * uUvScale + uUvOffset;
    gl_Position = uMVP * vec4(aPosition, 1.0);
}
"""

    const val THREE_D_SHADOW_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vTexCoord;
uniform vec4 uShadowColor;
uniform int uUseTexture;
uniform sampler2D uTexture;
uniform float uHardness;
uniform float uBlur;
out vec4 fragColor;

void main() {
    float mask = 0.0;
    if (uUseTexture == 1) {
        if (vTexCoord.x < 0.0 || vTexCoord.x > 1.0 || vTexCoord.y < 0.0 || vTexCoord.y > 1.0) discard;
        // Sample pre-blurred 2-pass separable Gaussian alpha FBO (100% continuous, zero banding!)
        float a = texture(uTexture, vTexCoord).a;
        float h = clamp(uHardness, 0.0, 1.0);
        // Low hardness -> pure linear/gentle photographic falloff; high hardness -> crisp silhouette edge
        float lo = mix(0.0, 0.36, h * h);
        float hi = mix(1.0, 0.50, h);
        float shaped = smoothstep(lo, max(lo + 0.04, hi), a);
        mask = mix(a, shaped, 0.35 + h * 0.65);
    } else {
        // Silky-smooth radial Gaussian ground shadow for 3D meshes (zero dark triangle overdraw)
        vec2 centered = (vTexCoord - vec2(0.5, 0.5)) * 2.0;
        float r = length(centered);
        float h = clamp(uHardness, 0.0, 1.0);
        float sigma = mix(0.46, 0.24, h);
        float g = exp(-(r * r) / (2.0 * sigma * sigma));
        float edgeFade = 1.0 - smoothstep(0.75, 1.0, r);
        mask = g * edgeFade;
    }
    float outAlpha = uShadowColor.a * mask;
    if (outAlpha < 0.002) discard;
    fragColor = vec4(uShadowColor.rgb, outAlpha);
}
"""

    fun linkProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("StudioShaders", "Program link failed: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("StudioShaders", "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
