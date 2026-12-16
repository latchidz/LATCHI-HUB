package com.winlator.renderer.effects;

import com.winlator.renderer.material.ScreenMaterial;

/** Optional five-tap spatial sharpening, not AI, FSR, or frame generation. Off by default. */
public final class LatchiSharpenEffect extends Effect {
    @Override protected ScreenMaterial createMaterial() {
        return new ScreenMaterial() {
            @Override protected String getFragmentShader() {
                return String.join("\n",
                    "precision highp float;",
                    "uniform sampler2D screenTexture;",
                    "uniform vec2 resolution;",
                    "in vec2 vUV;",
                    "layout(location = 0) out vec4 outFragColor;",
                    "void main() {",
                    "  vec2 d = 1.0 / max(resolution, vec2(1.0));",
                    "  vec4 c = texture(screenTexture, vUV);",
                    "  vec3 a = texture(screenTexture, vUV + vec2(d.x, 0.0)).rgb;",
                    "  vec3 b = texture(screenTexture, vUV - vec2(d.x, 0.0)).rgb;",
                    "  vec3 e = texture(screenTexture, vUV + vec2(0.0, d.y)).rgb;",
                    "  vec3 f = texture(screenTexture, vUV - vec2(0.0, d.y)).rgb;",
                    "  vec3 low = min(c.rgb, min(min(a,b), min(e,f)));",
                    "  vec3 high = max(c.rgb, max(max(a,b), max(e,f)));",
                    "  vec3 sharp = c.rgb + 0.15 * (4.0 * c.rgb - a - b - e - f);",
                    "  outFragColor = vec4(clamp(sharp, low, high), c.a);",
                    "}"
                );
            }
        };
    }
}
