package net.jr.experimental_features.minigame.glide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

record GlideCourse(List<String> starts, List<Link> links, List<String> cuts) {
    static final GlideCourse EMPTY = new GlideCourse(List.of(), List.of(), List.of());
    static final Codec<GlideCourse> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.listOf().optionalFieldOf("starts", List.of()).forGetter(GlideCourse::starts),
        Link.CODEC.listOf().optionalFieldOf("links", List.of()).forGetter(GlideCourse::links),
        Codec.STRING.listOf().optionalFieldOf("cuts", List.of()).forGetter(GlideCourse::cuts)
    ).apply(instance, GlideCourse::new));

    GlideCourse {
        starts = List.copyOf(starts);
        links = List.copyOf(links);
        cuts = List.copyOf(cuts);
    }

    GlideCourse connect(String source, String target) {
        Link link = new Link(source, target);
        if (this.links.contains(link)) {
            return this;
        }
        if (source.equals(target) || this.reachable(target, false).contains(source)) {
            throw new IllegalArgumentException("El enlace cerraría un bucle");
        }
        var updatedStarts = new ArrayList<>(this.starts);
        if (this.links.stream().noneMatch(edge -> edge.from.equals(source) || edge.to.equals(source))
            && !updatedStarts.contains(source)) {
            updatedStarts.add(source);
        }
        updatedStarts.remove(target);
        var updatedLinks = new ArrayList<>(this.links);
        updatedLinks.add(link);
        return new GlideCourse(updatedStarts, updatedLinks, this.cuts);
    }

    GlideCourse toggleCut(String source) {
        if (this.links.stream().noneMatch(link -> link.from.equals(source))) {
            throw new IllegalArgumentException("El anillo no tiene salidas");
        }
        var updated = new ArrayList<>(this.cuts);
        if (!updated.remove(source)) {
            updated.add(source);
        }
        return new GlideCourse(this.starts, this.links, updated);
    }

    GlideCourse toggleStart(String id) {
        var updated = new ArrayList<>(this.starts);
        if (!updated.remove(id)) {
            updated.add(id);
        }
        return new GlideCourse(updated, this.links, this.cuts);
    }

    GlideCourse remove(String id) {
        return new GlideCourse(this.starts.stream().filter(start -> !start.equals(id)).toList(),
            this.links.stream().filter(link -> !link.from.equals(id) && !link.to.equals(id)).toList(),
            this.cuts.stream().filter(cut -> !cut.equals(id)).toList());
    }

    List<String> next(String id) {
        return this.cuts.contains(id) ? List.of() : this.targets(id);
    }

    private List<String> targets(String id) {
        return this.links.stream().filter(link -> link.from.equals(id)).map(Link::to).distinct().toList();
    }

    Set<String> reachable(String root, boolean followCuts) {
        Set<String> visited = new HashSet<>();
        var queue = new ArrayDeque<String>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String from = queue.removeFirst();
            if (visited.add(from)) {
                queue.addAll(followCuts ? this.targets(from) : this.next(from));
            }
        }
        return visited;
    }

    boolean unfinishedAt(String id) {
        return this.cuts.contains(id) && !this.targets(id).isEmpty();
    }

    Map<String, String> labels() {
        Map<String, String> labels = new LinkedHashMap<>();
        for (String root : this.starts) {
            List<String> current = List.of(root);
            int index = 0;
            while (!current.isEmpty()) {
                List<String> next = new ArrayList<>();
                for (int branch = 0; branch < current.size(); branch++) {
                    String id = current.get(branch);
                    if (!labels.containsKey(id)) {
                        String suffix = current.size() > 1 ? Character.toString('A' + branch) : "";
                        labels.put(id, index + suffix);
                        next.addAll(this.next(id));
                    }
                }
                current = next.stream().filter(id -> !labels.containsKey(id)).distinct().toList();
                index++;
            }
        }
        return Map.copyOf(labels);
    }

    record Link(String from, String to) {
        private static final Codec<Link> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("from").forGetter(Link::from),
            Codec.STRING.fieldOf("to").forGetter(Link::to)
        ).apply(instance, Link::new));
    }
}
