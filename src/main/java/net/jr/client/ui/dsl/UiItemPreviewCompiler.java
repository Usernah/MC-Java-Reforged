package net.jr.client.ui.dsl;

import java.util.List;
import net.jr.client.ui.dsl.UiCompiledDocument.DataType;
import net.jr.client.ui.dsl.UiCompiledDocument.ItemPreviewDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.ItemPreviewKind;
import net.jr.client.ui.dsl.UiDocument.Node;

record UiItemPreviewCompiler(UiElementContext context, String name, ItemPreviewKind kind) implements UiElementCompiler {
    @Override
    public ItemPreviewDefinition compile(UiDocument document, Node node, boolean allowThis) throws UiCompileException {
        List<String> properties = this.kind == ItemPreviewKind.BANNER
            ? List.of("stack", "x", "y", "w", "h", "scale")
            : List.of("stack", "x", "y", "w", "h");
        UiNodeBody body = this.context.body(document, node, properties, List.of());
        var expressions = this.context.expressions();
        var stack = expressions.any(document, body.require("stack"), allowThis, 0);
        return new ItemPreviewDefinition(
            this.context.id(document, node), this.kind,
            data -> stack.resolve(data.expecting(DataType.ITEM)),
            expressions.number(document, body.require("x"), allowThis, 0),
            expressions.number(document, body.require("y"), allowThis, 0),
            expressions.number(document, body.require("w"), allowThis, 0),
            expressions.number(document, body.require("h"), allowThis, 0),
            body.property("scale") == null ? expressions.constant(1.0F)
                : expressions.number(document, body.property("scale"), allowThis, 0)
        );
    }
}
