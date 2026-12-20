package net.jr.client.ui.dsl;

import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.client.components.elements.TextElement.ScrollType;
import net.jr.client.components.elements.VisualAnchor;
import net.jr.client.ui.dsl.UiCompiledDocument.Expression;
import net.jr.client.ui.dsl.UiCompiledDocument.TextDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.TextScrollDefinition;
import net.jr.client.ui.dsl.UiDocument.Node;
import net.jr.client.ui.dsl.UiDocument.Property;
import net.jr.client.ui.dsl.UiDocument.Value;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

final class UiTextCompiler implements UiElementCompiler {
    private final UiElementContext context;

    UiTextCompiler(UiElementContext context) {
        this.context = context;
    }

    @Override
    public String name() {
        return "text";
    }

    @Override
    public TextDefinition compile(UiDocument document, Node node, boolean allowThis)
        throws UiCompileException {
        return this.compileContent(
            document,
            node,
            allowThis,
            this.context.id(document, node),
            true
        );
    }

    TextDefinition compileContent(
        UiDocument document,
        Node node,
        boolean allowThis,
        String id,
        boolean positioned
    ) throws UiCompileException {
        UiNodeBody body = this.context.body(
            document,
            node,
            positioned ? List.of(
                "literal", "translatable", "component", "anchor", "safe_zone", "x", "y", "scale", "glyph_scale", "color", "shadow",
                "shadow_color", "outline", "align", "font", "bold", "italic", "underlined",
                "strikethrough", "obfuscated", "legacy_shadow"
            ) : List.of(
                "literal", "translatable", "component", "scale", "glyph_scale", "color", "shadow", "shadow_color",
                "outline", "align", "font", "bold", "italic", "underlined",
                "strikethrough", "obfuscated", "legacy_shadow"
            ),
            positioned ? List.of("scroll") : List.of()
        );
        Value literalValue = body.property("literal");
        Value translatableValue = body.property("translatable");
        Value componentValue = body.property("component");
        if ((literalValue == null ? 0 : 1) + (translatableValue == null ? 0 : 1) + (componentValue == null ? 0 : 1) != 1) {
            throw this.context.error(document, node.position(),
                "Text requires exactly one of 'literal', 'translatable' or 'component'");
        }

        Expression<String> literal = literalValue == null
            ? null
            : this.context.expressions().textString(document, literalValue, allowThis, 0);
        Expression<String> translatable = translatableValue == null
            ? null
            : this.context.expressions().textString(document, translatableValue, allowThis, 0);
        Expression<Component> component = null;
        if (componentValue != null) {
            Expression<Object> value = this.context.expressions().any(document, componentValue, allowThis, 0);
            component = data -> switch (value.resolve(data)) {
                case Component text -> text;
                case String text -> Component.literal(text);
                default -> throw new IllegalArgumentException("Expected a text component");
            };
        }
        Expression<VisualAnchor> anchor = this.context.expressions().visualAnchor(document, positioned ? body.property("anchor") : null, body.property("safe_zone"), allowThis);
        Expression<Float> x = positioned
            ? this.context.expressions().number(document, body.require("x"), allowThis, 0)
            : this.context.expressions().constant(0.0F);
        Expression<Float> y = positioned
            ? this.context.expressions().number(document, body.require("y"), allowThis, 0)
            : this.context.expressions().constant(0.0F);
        Expression<Float> scale = body.property("scale") == null
            ? this.context.expressions().constant(1.0F)
            : this.context.expressions().number(document, body.property("scale"), allowThis, 0);
        Expression<Float> glyphScale = body.property("glyph_scale") == null
            ? this.context.expressions().constant(1.0F)
            : this.context.expressions().number(document, body.property("glyph_scale"), allowThis, 0);
        Expression<Integer> color = body.property("color") == null
            ? this.context.expressions().constant(0xFFFFFFFF)
            : this.context.expressions().color(document, body.property("color"), allowThis, 0);
        Expression<Boolean> bold = body.property("bold") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("bold"), allowThis, 0);
        Expression<Boolean> italic = body.property("italic") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("italic"), allowThis, 0);
        Expression<Boolean> underlined = body.property("underlined") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("underlined"), allowThis, 0);
        Expression<Boolean> strikethrough = body.property("strikethrough") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("strikethrough"), allowThis, 0);
        Expression<Boolean> obfuscated = body.property("obfuscated") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("obfuscated"), allowThis, 0);
        Expression<Boolean> shadow = body.property("shadow") == null
            ? this.context.expressions().constant(false)
            : this.context.expressions().bool(document, body.property("shadow"), allowThis, 0);
        Expression<Integer> shadowColor = body.property("shadow_color") == null
            ? null
            : this.context.expressions().color(document, body.property("shadow_color"), allowThis, 0);
        Expression<Boolean> legacyShadow =
                body.property("legacy_shadow") == null
                        ? this.context.expressions().constant(false)
                        : this.context.expressions().bool(
                        document,
                        body.property("legacy_shadow"),
                        allowThis,
                        0
                );
        Expression<Integer> outline = body.property("outline") == null
            ? null
            : this.context.expressions().color(document, body.property("outline"), allowThis, 0);
        Expression<Draw.TextAlign> align = body.property("align") == null
            ? this.context.expressions().constant(Draw.TextAlign.LEFT)
            : this.context.expressions().textAlign(document, body.property("align"), allowThis, 0);
        Expression<Asset> font = body.property("font") == null
            ? null
            : this.context.expressions().asset(document, body.property("font"), allowThis, 0);

        return new TextDefinition(
            id, literal, translatable, component, anchor, x, y, scale, glyphScale, color, bold, italic,
            underlined, strikethrough, obfuscated, shadow, shadowColor, outline, align, font, legacyShadow,
            this.compileScroll(document, body.node("scroll"), allowThis)
        );
    }

    private TextScrollDefinition compileScroll(UiDocument document, Node scroll, boolean allowThis)
        throws UiCompileException {
        if (scroll == null) return null;

        UiNodeBody body = this.context.body(document, scroll, List.of("w", "mode", "speed", "pause"), List.of());
        var expressions = this.context.expressions();
        Value mode = body.property("mode");
        Value speed = body.property("speed");
        Value pause = body.property("pause");
        return new TextScrollDefinition(
            expressions.number(document, body.require("w"), allowThis, 0),
            mode == null ? expressions.constant(ScrollType.PING_PONG) : this.scrollMode(document, mode, allowThis),
            speed == null ? null : expressions.number(document, speed, allowThis, 0),
            pause == null ? null : expressions.integer(document, pause, allowThis, 0)
        );
    }

    private Expression<ScrollType> scrollMode(UiDocument document, Value value, boolean allowThis)
        throws UiCompileException {
        var expressions = this.context.expressions();
        String literal = switch (value) {
            case UiDocument.BareValue bare -> bare.value();
            case UiDocument.StringValue string -> string.value();
            default -> null;
        };
        if (literal != null) {
            try {
                return expressions.constant(parseScrollMode(literal));
            } catch (IllegalArgumentException exception) {
                throw this.context.error(document, value.position(), exception.getMessage());
            }
        }
        Expression<String> mode = expressions.string(document, value, allowThis, 0);
        return data -> parseScrollMode(mode.resolve(data));
    }

    private static ScrollType parseScrollMode(String mode) {
        return switch (mode.toLowerCase(Locale.ROOT)) {
            case "loop" -> ScrollType.LOOP;
            case "ping_pong" -> ScrollType.PING_PONG;
            default -> throw new IllegalArgumentException("Text scroll mode must be loop or ping_pong");
        };
    }
}

