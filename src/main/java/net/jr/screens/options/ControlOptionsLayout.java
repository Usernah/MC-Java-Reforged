package net.jr.screens.options;

import java.util.ArrayList;
import java.util.List;
import net.jr.api.client.ui.UiFile;
import net.jr.client.ui.dsl.UiDocument;
import net.jr.client.ui.dsl.UiDocument.BlueprintUse;
import net.jr.client.ui.dsl.UiDocument.Node;
import net.jr.client.ui.dsl.UiDocument.Statement;
import net.jr.client.ui.dsl.UiDocument.StringValue;
import net.jr.registry.ModUi;
import net.minecraft.client.Minecraft;

public final class ControlOptionsLayout {
    private ControlOptionsLayout() {
    }

    public static UiDocument extend(UiFile file, UiDocument document) {
        if (file.equals(ModUi.CONTROLS_OPTIONS_SCN)) {
            return append(document, "slider_option", "controller_theme", spanish() ? "Tema de mando" : "Controller Theme");
        }
        if (file.equals(ModUi.CONTROLLER_OPTIONS_SCN)) {
            return append(document, "toggle_option", "nintendo_layout", spanish() ? "Distribuci\u00f3n de Nintendo" : "Nintendo Layout");
        }
        return document;
    }

    private static boolean spanish() {
        var minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.options != null && minecraft.options.languageCode.startsWith("es_");
    }

    private static UiDocument append(UiDocument document, String blueprint, String id, String label) {
        var statements = document.statements().stream()
                .map(statement -> extendPage(statement, blueprint, id, label)).toList();
        return new UiDocument(document.source(), document.type(), statements, document.sourceText());
    }

    private static Statement extendPage(Statement statement, String blueprint, String id, String label) {
        if (statement instanceof Node node && (node.name().equals("screen") || node.name().equals("content"))) {
            var body = node.body().stream().map(child -> extendPage(child, blueprint, id, label)).toList();
            return new Node(node.name(), node.arguments(), body, node.position());
        }
        if (!(statement instanceof BlueprintUse page) || !page.path().equals(List.of("OPTIONS_CONTROLS", "page"))) {
            return statement;
        }
        var rows = new ArrayList<>(page.content());
        for (Statement row : rows) {
            if (row instanceof BlueprintUse use && !use.arguments().isEmpty()
                    && use.arguments().getFirst() instanceof StringValue key && key.value().equals(id)) {
                return page;
            }
        }
        var position = page.position();
        rows.add(new BlueprintUse(List.of("OPTIONS_CONTROLS", blueprint),
                List.of(new StringValue(id, position), new StringValue(label, position)),
                List.of(), List.of(), false, true, position));
        return new BlueprintUse(page.path(), page.arguments(), page.members(), rows, true, page.registeredStyle(), position);
    }
}
