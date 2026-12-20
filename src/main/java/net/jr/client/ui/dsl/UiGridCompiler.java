package net.jr.client.ui.dsl;

import net.jr.client.components.widgets.GridDirection;
import net.jr.client.ui.dsl.UiCompiledDocument.GridDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.EntryDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.ScrollbarDefinition;
import net.jr.client.ui.dsl.UiDocument.Node;
import net.jr.client.ui.dsl.UiDocument.Property;
import net.jr.client.ui.dsl.UiDocument.Statement;
import net.jr.client.ui.dsl.UiDocument.Value;
import net.jr.client.ui.dsl.UiBlueprintCompiler.Key;

import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class UiGridCompiler implements UiLayoutCompiler {
    private final String name;

    UiGridCompiler(String name) {
        this.name = name;
    }

    @Override
    public String name() {
        return this.name;
    }

    @Override
    public GridDefinition compile(
        UiLayoutContext context,
        UiDocument document,
        Node node,
        Deque<Key> expansionStack,
        boolean allowThis
    ) throws UiCompileException {
        if (allowThis) {
            throw context.elements().error(document, node.position(),
                "A visual-only block cannot contain a grid");
        }
        Map<String, Value> properties = new LinkedHashMap<>();
        List<Statement> children = new ArrayList<>();
        List<String> allowed = List.of(
            "id", "anchor", "safe_zone", "x", "y", "columns", "horizontal_gap", "vertical_gap", "direction"
        );
        boolean scrollable = this.name.equals("grid_list");
        for (Statement statement : node.body()) {
            if (statement instanceof Property property) {
                if (!allowed.contains(property.name()) && !(scrollable
                        && List.of("w", "h", "cell_width", "cell_height", "clip_padding").contains(property.name()))) {
                    context.report(context.elements().error(document, property.position(),
                        "Unsupported property '" + property.name() + "' in 'grid'"));
                    continue;
                }
                if (properties.putIfAbsent(property.name(), property.value()) != null) {
                    context.report(context.elements().error(document, property.position(),
                        "Duplicate property '" + property.name() + "'"));
                }
            } else {
                children.add(statement);
            }
        }

        Value anchor = properties.get("anchor");
        Value horizontalGap = properties.get("horizontal_gap");
        Value verticalGap = properties.get("vertical_gap");
        var expressions = context.elements().expressions();
        String id = context.elements().id(document, node);
        UiCompiledDocument.GridListViewport viewport = scrollable
            ? new UiCompiledDocument.GridListViewport(
                expressions.number(document, requireGridProperty(document, node, properties, "w"), false, 0),
                expressions.number(document, requireGridProperty(document, node, properties, "h"), false, 0),
                properties.containsKey("cell_width")
                    ? expressions.integer(document, properties.get("cell_width"), false, 0) : expressions.constant(0),
                properties.containsKey("cell_height")
                    ? expressions.integer(document, properties.get("cell_height"), false, 0) : expressions.constant(0),
                properties.containsKey("clip_padding")
                    ? expressions.number(document, properties.get("clip_padding"), false, 0) : expressions.constant(0.0F)
            )
            : null;
        List<EntryDefinition> entries = new ArrayList<>();
        ScrollbarDefinition scrollbar = null;
        for (EntryDefinition entry : context.compile(document, children, false, Map.of(), expansionStack, scrollable)) {
            if (entry instanceof ScrollbarDefinition definition) {
                if (scrollbar != null) {
                    throw context.elements().error(document, node.position(), "A grid_list can only contain one scrollbar");
                }
                scrollbar = definition;
            } else {
                entries.add(entry);
            }
        }
        return new GridDefinition(
            id,
            expressions.visualAnchor(document, anchor, properties.get("safe_zone"), false),
            context.elements().expressions().number(document, requireGridProperty(document, node, properties, "x"), false, 0),
            context.elements().expressions().number(document, requireGridProperty(document, node, properties, "y"), false, 0),
            context.elements().expressions().integer(document, requireGridProperty(document, node, properties, "columns"), false, 0),
            horizontalGap == null ? context.elements().expressions().constant(0) : context.elements().expressions().integer(document, horizontalGap, false, 0),
            verticalGap == null ? context.elements().expressions().constant(0) : context.elements().expressions().integer(document, verticalGap, false, 0),
            context.elements().expressions().gridDirection(
                document,
                requireGridProperty(document, node, properties, "direction"),
                false,
                0
            ),
            viewport,
            scrollbar,
            entries
        );
    }

    private static Value requireGridProperty(
        UiDocument document,
        Node node,
        Map<String, Value> properties,
        String name
    ) throws UiCompileException {
        Value value = properties.get(name);
        if (value == null) {
            throw new UiCompileException(
                document.source(), node.position(), "Missing required property '" + name + "' in 'grid'"
            );
        }
        return value;
    }

}

