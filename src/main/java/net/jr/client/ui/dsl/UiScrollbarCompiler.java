package net.jr.client.ui.dsl;

import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.jr.client.ui.dsl.UiBlueprintCompiler.Key;
import net.jr.client.ui.dsl.UiCompiledDocument.EntryDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.ScrollbarDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.ScrollbarHandle;
import net.jr.client.ui.dsl.UiDocument.Node;

final class UiScrollbarCompiler implements UiLayoutCompiler {
    @Override
    public String name() {
        return "scrollbar";
    }

    @Override
    public ScrollbarDefinition compile(UiLayoutContext context, UiDocument document, Node node,
                                       Deque<Key> stack, boolean allowThis) throws UiCompileException {
        if (allowThis || !context.scrollbarAllowed()) {
            throw context.elements().error(document, node.position(),
                "A scrollbar must be declared inside a grid_list");
        }
        UiNodeBody body = context.elements().body(document, node,
            List.of("id", "x", "y", "w", "h"), List.of("track", "handle"));
        Node handle = body.node("handle");
        if (handle == null) {
            throw context.elements().error(document, node.position(), "A scrollbar requires a handle block");
        }
        UiNodeBody handleBody = context.elements().body(document, handle,
            List.of("w", "h"), List.of("renderables"));
        var expressions = context.elements().expressions();
        return new ScrollbarDefinition(
            context.elements().id(document, node),
            expressions.number(document, body.require("x"), false, 0),
            expressions.number(document, body.require("y"), false, 0),
            expressions.number(document, body.require("w"), false, 0),
            expressions.number(document, body.require("h"), false, 0),
            new ScrollbarHandle(
                expressions.number(document, handleBody.require("w"), false, 0),
                expressions.number(document, handleBody.require("h"), false, 0),
                compileVisuals(context, document, handleBody.node("renderables"), stack)
            ),
            compileVisuals(context, document, body.node("track"), stack)
        );
    }

    private static List<EntryDefinition> compileVisuals(UiLayoutContext context, UiDocument document,
                                                        Node block, Deque<Key> stack) throws UiCompileException {
        if (block == null) return List.of();
        List<EntryDefinition> entries = context.compile(document, block.body(), true, Map.of(), stack);
        context.requireVisual(document, block, entries);
        return entries;
    }
}
