package net.jr.client.ui.dsl;

import java.util.List;
import net.jr.client.ui.dsl.UiCompiledDocument.ItemDefinition;
import net.jr.client.ui.dsl.UiDocument.Node;

final class UiItemCompiler implements UiElementCompiler {
    private final UiElementContext context;

    UiItemCompiler(UiElementContext context) {
        this.context = context;
    }

    @Override
    public String name() {
        return "item";
    }

    @Override
    public ItemDefinition compile(UiDocument document, Node node, boolean allowThis) throws UiCompileException {
        String id = this.context.id(document, node);
        UiNodeBody body = this.context.body(document, node, List.of("stack", "x", "y", "size", "alpha"), List.of());
        UiExpressionCompiler expressions = this.context.expressions();
        var stack = expressions.any(document, body.require("stack"), allowThis, 0);
        return new ItemDefinition(
            id,
            data -> stack.resolve(data.expecting(UiCompiledDocument.DataType.ITEM)),
            expressions.number(document, body.require("x"), allowThis, 0),
            expressions.number(document, body.require("y"), allowThis, 0),
            expressions.integer(document, body.require("size"), allowThis, 0),
            body.property("alpha") == null ? UiExpressionCompiler.constant(1.0F)
                : expressions.number(document, body.property("alpha"), allowThis, 0)
        );
    }
}
