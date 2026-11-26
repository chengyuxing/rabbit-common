package tests;

import com.github.chengyuxing.common.tree.Node;
import com.github.chengyuxing.common.tree.Tree;
import org.junit.Test;

import java.util.*;
import java.util.stream.Collectors;

import static com.github.chengyuxing.common.tree.Tree.SiblingPosition.*;
import static org.junit.Assert.*;

public class TreeRegressionTest {
    static List<NodeA<Long>> fixture() {
        return Arrays.asList(new NodeA<>(3L, 2L, "leaf"), new NodeA<>(1L, null, "root-a"),
                new NodeA<>(2L, 1L, "branch"), new NodeA<>(4L, null, "root-b"),
                new NodeA<>(5L, 99L, "orphan"));
    }

    static <ID> List<ID> ids(List<NodeA<ID>> nodes) {
        return nodes.stream().map(NodeA::getId).collect(Collectors.toList());
    }

    @Test
    public void buildingCopiesInheritedPayloadWithoutChangingInputNodes() {
        Tree<NodeA<Long>, Long> source = new Tree<>(Arrays.asList(
                new NodeA<>(99L, null, "old-parent"),
                new NodeA<>(1L, 99L, "root"),
                new NodeA<>(9L, 1L, "old-child")));
        NodeA<Long> input = source.getNode(1L);
        input.payload.put("key", "value");
        input.getAttributes().put("key", "value");

        Tree<NodeA<Long>, Long> tree = new Tree<>(Collections.singletonList(input));
        NodeA<Long> root = tree.getNode(1L);
        assertNotSame(input, root);
        assertEquals("root", root.label);
        assertSame(input.payload, root.payload);
        assertEquals(input.getAttributes(), root.getAttributes());
        root.getAttributes().put("key", "updated");
        assertEquals("value", input.getAttributes().get("key"));
        assertNull(root.getParent());
        assertTrue(root.viewChildren().isEmpty());
        assertSame(source.getNode(99L), input.getParent());
        assertEquals(Collections.singletonList(9L), ids(input.viewChildren()));
        root.label = "updated";
        assertEquals("root", input.label);
    }

    @Test
    public void rootsAndIndexOrderMatchTheTypescriptFixture() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        assertEquals(Arrays.asList(1L, 4L), ids(tree.getRoots()));
        assertEquals(2, tree.getRootCount());
        assertEquals(5, tree.size());
        assertFalse(tree.isEmpty());
        assertEquals(Arrays.asList(3L, 1L, 2L, 4L, 5L), tree.search(node -> true));
        assertTrue(tree.hasChildren(1L));
        assertTrue(tree.hasChildren(2L));
        assertFalse(tree.hasChildren(3L));
        assertFalse(tree.hasChildren(999L));
        assertSame(tree.getNode(1L), tree.getNode(2L).getParent());
        assertNull(tree.getNode(5L).getParent());
        assertEquals(Long.valueOf(99), tree.getNode(5L).getPid());
    }

    @Test
    public void contextSearchUsesIndexOrderAndDeduplicatesTheFirstOccurrence() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        assertEquals(Arrays.asList(3L, 2L, 1L),
                tree.searchWithContext(node -> node.getId() == 2L || node.getId() == 3L));
        assertEquals(Arrays.asList(2L, 1L, 3L), tree.searchWithContext(node -> node.getId() == 2L));
        assertEquals(Collections.singletonList(5L), tree.searchWithContext(node -> node.getId() == 5L));
        assertTrue(tree.searchWithContext(node -> false).isEmpty());
    }

    @Test
    public void subtreeAdditionCopiesLinkedNodesAndIndexesEveryDescendant() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        Tree<NodeA<Long>, Long> source = new Tree<>(Arrays.asList(
                new NodeA<>(77L, null, "previous-parent"),
                new NodeA<>(6L, 77L, "added-root"),
                new NodeA<>(7L, 6L, "added-child"),
                new NodeA<>(8L, 7L, "added-grandchild")));

        tree.addNode(null, source.getNode(6L));
        NodeA<Long> addedLeaf = new NodeA<>(9L, null, "added-leaf");
        tree.addNode(2L, addedLeaf);

        NodeA<Long> root = tree.getNode(6L);
        NodeA<Long> child = tree.getNode(7L);
        NodeA<Long> grandchild = tree.getNode(8L);
        assertNotSame(source.getNode(6L), root);
        assertNotSame(source.getNode(7L), child);
        assertNotSame(source.getNode(8L), grandchild);
        assertSame(child, grandchild.getParent());
        assertEquals(Long.valueOf(7), grandchild.getPid());
        assertSame(addedLeaf, tree.getNode(9L));
        assertSame(tree.getNode(2L), addedLeaf.getParent());
        assertNull(root.getPid());
        assertNull(root.getParent());
        assertEquals(Arrays.asList(77L, 6L, 7L, 8L), ids(source.getPath(8L)));
        assertEquals(Arrays.asList(1L, 4L, 6L), ids(tree.getRoots()));
        assertEquals(Arrays.asList(7L, 6L), ids(tree.getAncestors(8L)));
        assertEquals(Arrays.asList(3L, 9L), ids(tree.getDescendants(2L)));
        assertEquals(Arrays.asList(1L, 2L, 3L, 9L, 4L, 6L, 7L, 8L), ids(tree.toFlat()));
        assertEquals(9, tree.size());
    }

    @Test
    public void missingParentsDoNotAddNodesAndOrphansDoNotBecomeRoots() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Collections.singletonList(new NodeA<>(5L, 99L, "orphan")));
        assertTrue(tree.isEmpty());
        assertEquals(0, tree.getRootCount());
        assertEquals(1, tree.size());
        assertTrue(tree.toFlat().isEmpty());
        expectIllegal(() -> tree.addNode(99L, new NodeA<>(6L, null, "missing-parent")));
        assertNull(tree.getNode(6L));
        assertEquals(1, tree.size());
        tree.removeNode(5L);
        assertEquals(0, tree.size());
    }

    @Test
    public void partialUpdatesCopyPayloadFieldsButExcludeParentAndChildren() {
        List<NodeA<Long>> input = fixture();
        Tree<NodeA<Long>, Long> tree = new Tree<>(input);
        tree.updateNode(2L, Collections.singletonMap("label", "updated"));
        assertEquals("updated", tree.getNode(2L).label);
        assertEquals("branch", input.get(2).label);
        expectIllegal(() -> tree.updateNode(2L, Collections.singletonMap("children", Collections.emptyList())));
        expectIllegal(() -> tree.updateNode(2L, Collections.singletonMap("parent", null)));
        expectIllegal(() -> tree.updateNode(2L, Collections.singletonMap("unknown", "value")));
        expectIllegal(() -> tree.updateNode(2L, Collections.singletonMap("STATIC_VALUE", "value")));
        assertEquals(Collections.singletonList(3L), ids(tree.getNode(2L).viewChildren()));
        assertSame(tree.getNode(1L), tree.getNode(2L).getParent());
        tree.updateNode(999L, Collections.singletonMap("label", "ignored"));
    }

    @Test
    public void identifierUpdatesAreRejectedBeforeChangingPayloadOrIndexes() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        NodeA<Long> node = tree.getNode(2L);
        Map<String, Object> updates = new LinkedHashMap<>();
        updates.put("label", "must remain unchanged");
        updates.put("id", 20L);
        expectIllegal(() -> tree.updateNode(2L, updates));
        expectIllegal(() -> tree.updateNode(2L, Collections.singletonMap("pid", 4L)));
        assertEquals("branch", node.label);
        assertSame(node, tree.getNode(2L));
        assertNull(tree.getNode(20L));
        assertEquals(Long.valueOf(2), node.getId());
        assertEquals(Long.valueOf(1), node.getPid());
        assertSame(tree.getNode(1L), node.getParent());
    }

    @Test
    public void removingBranchesAndRootsRemovesTheirDescendantIndexEntries() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        tree.addNode(2L, new NodeA<>(9L, null, "added-leaf"));
        tree.removeNode(2L);
        for (long id : new long[]{2, 3, 9}) {
            assertNull(tree.getNode(id));
        }
        assertFalse(tree.hasChildren(1L));
        assertEquals(Arrays.asList(1L, 4L, 5L), tree.search(node -> true));
        assertEquals(Arrays.asList(1L, 4L), ids(tree.toFlat()));
        tree.removeNode(1L);
        assertEquals(Collections.singletonList(4L), ids(tree.getRoots()));
        tree.removeNode(999L);
        assertEquals(2, tree.size());
    }

    @Test
    public void flatteningProducesCopiesWithoutParentOrChildrenAndExcludesOrphans() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        List<NodeA<Long>> flat = tree.toFlat();
        assertEquals(Arrays.asList(1L, 2L, 3L, 4L), ids(flat));
        for (NodeA<Long> node : flat) {
            assertNotSame(tree.getNode(node.getId()), node);
            assertTrue(node.viewChildren().isEmpty());
            assertNull(node.getParent());
            assertSame(tree.getNode(node.getId()).payload, node.payload);
        }
        flat.get(1).label = "changed";
        assertEquals("branch", tree.getNode(2L).label);
        assertEquals(Arrays.asList(2L, 1L), ids(tree.getAncestors(3L)));
        assertEquals(Arrays.asList(2L, 3L), ids(tree.getDescendants(1L)));
        assertTrue(tree.getAncestors(999L).isEmpty());
        assertTrue(tree.getDescendants(999L).isEmpty());
    }

    @Test
    public void siblingListsIncludeSelfAndPositionsMatchTheFrontend() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        assertEquals(tree.getRoots(), tree.getSiblings(1L));
        assertEquals(Collections.singletonList(2L), ids(tree.getSiblings(2L)));
        assertSame(tree.getNode(4L), tree.getSibling(1L, NEXT));
        assertSame(tree.getNode(1L), tree.getSibling(4L, PREVIOUS));
        assertSame(tree.getNode(1L), tree.getSibling(4L, FIRST));
        assertSame(tree.getNode(4L), tree.getSibling(1L, LAST));
        assertNull(tree.getSibling(1L, PREVIOUS));
        assertNull(tree.getSibling(4L, NEXT));
        assertSame(tree.getNode(2L), tree.getSibling(2L, FIRST));
        assertNull(tree.getSibling(2L, NEXT));
        assertEquals(tree.getRoots(), tree.getSiblings(5L));
        assertSame(tree.getNode(1L), tree.getSibling(5L, NEXT));
        assertTrue(tree.getSiblings(999L).isEmpty());
        assertNull(tree.getSibling(999L, FIRST));
    }

    @Test
    public void siblingPositionUsesIdentityEvenForNodesWithEqualPayloads() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(
                new EqualNodeA(1L), new EqualNodeA(2L), new EqualNodeA(3L)));
        assertEquals(tree.getNode(1L), tree.getNode(2L));
        assertSame(tree.getNode(3L), tree.getSibling(2L, NEXT));
        assertSame(tree.getNode(1L), tree.getSibling(2L, PREVIOUS));
    }

    @Test
    public void nullPidAloneIdentifiesRootsAcrossDifferentIdTypes() {
        Tree<NodeA<String>, String> strings = new Tree<>(Arrays.asList(
                new NodeA<>("child", "", "child"), new NodeA<>("", null, "root")));
        assertEquals(Collections.singletonList(""), ids(strings.getRoots()));
        assertEquals(Collections.singletonList("child"), ids(strings.getDescendants("")));
        Tree<NodeA<Integer>, Integer> numbers = new Tree<>(Arrays.asList(
                new NodeA<>(1, 0, "child"), new NodeA<>(0, null, "root")));
        assertEquals(Collections.singletonList(0), ids(numbers.getRoots()));
        assertSame(numbers.getNode(0), numbers.getNode(1).getParent());
        Tree<NodeA<Long>, Long> empty = new Tree<>(Collections.<NodeA<Long>>emptyList());
        assertTrue(empty.isEmpty());
        assertEquals(0, empty.getRootCount());
        assertEquals(0, empty.size());
    }

    @Test
    public void explicitCopiersSupportNodesWithoutNoArgConstructors() {
        NoDefaultNode input = new NoDefaultNode("root");
        expectIllegal(() -> new Tree<>(Collections.singletonList(input)));
        Tree<NoDefaultNode, String> tree = new Tree<>(Collections.singletonList(input), NoDefaultNode::new);
        assertNotSame(input, tree.getNode("root"));
        assertNotSame(tree.getNode("root"), tree.toFlat().get(0));
        expectIllegal(() -> new Tree<>(Collections.singletonList(input), node -> node));
        try {
            new Tree<>(Collections.singletonList(input), node -> null);
            fail("Expected null copier result to fail");
        } catch (NullPointerException expected) {
            assertEquals("Node copier returned null", expected.getMessage());
        }
    }

    private static void expectIllegal(Runnable action) {
        try {
            action.run();
            fail("Expected an invalid node operation to fail");
        } catch (IllegalArgumentException expected) {
            // Invalid copy contracts and excluded/unknown fields are rejected.
        }
    }

    static class Payload<ID> extends Node<NodeA<ID>, ID> {
        static final String STATIC_VALUE = "constant";
        String label;
        Map<String, String> payload = new HashMap<>();

        Payload() {
        }

        Payload(ID id, ID pid, String label) {
            super(id, pid);
            this.label = label;
        }
    }

    static class NodeA<ID> extends Payload<ID> {
        NodeA() {
        }

        NodeA(ID id, ID pid, String label) {
            super(id, pid, label);
        }
    }

    static class EqualNodeA extends NodeA<Long> {
        private EqualNodeA() {}
        EqualNodeA(Long id) { super(id, null, "equal"); }
        @Override public boolean equals(Object other) { return other instanceof EqualNodeA; }
        @Override public int hashCode() { return 1; }
    }

    static class NoDefaultNode extends Node<NoDefaultNode, String> {
        NoDefaultNode(String id) {
            this(id, null);
        }

        NoDefaultNode(String id, String pid) {
            super(id, pid);
        }

        NoDefaultNode(NoDefaultNode node) {
            this(node.getId(), node.getPid());
        }
    }
}
