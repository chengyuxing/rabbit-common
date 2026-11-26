package tests;

import com.github.chengyuxing.common.tree.Tree;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;
import static tests.TreeRegressionTest.*;

public class TreeOperationsRegressionTest {
    @Test
    public void constructionRejectsDuplicateAndNullIdsWithoutChangingInputs() {
        Tree<NodeA<Long>, Long> source = new Tree<>(Arrays.asList(
                new NodeA<>(1L, null, "first"), new NodeA<>(7L, 1L, "untouched")));
        NodeA<Long> first = source.getNode(1L);

        invalid(() -> new Tree<>(Arrays.asList(first, new NodeA<>(1L, null, "duplicate"))));
        invalid(() -> new Tree<>(Collections.singletonList(new NodeA<Long>())));
        invalid(() -> new Tree<>(Collections.singletonList((NodeA<Long>) null)));
        assertEquals(Collections.singletonList(7L), ids(first.viewChildren()));
        assertSame(first, source.getNode(7L).getParent());
        assertNull(first.getParent());
    }

    @Test
    public void constructionRejectsSelfReferencesAndCyclesEvenWithoutRoots() {
        invalid(() -> new Tree<>(Collections.singletonList(new NodeA<>(1L, 1L, "self"))));
        invalid(() -> new Tree<>(Arrays.asList(new NodeA<>(1L, 2L, "a"), new NodeA<>(2L, 1L, "b"))));
        invalid(() -> new Tree<>(Arrays.asList(new NodeA<>(0L, null, "root"), new NodeA<>(1L, 2L, "a"),
                new NodeA<>(2L, 3L, "b"), new NodeA<>(3L, 1L, "c"))));
    }

    @Test
    public void missingParentDoesNotMutateTheSuppliedSubtree() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        Tree<NodeA<Long>, Long> source = new Tree<>(Arrays.asList(
                new NodeA<>(777L, null, "old"),
                new NodeA<>(6L, 777L, "new"),
                new NodeA<>(7L, 6L, "child")));

        invalid(() -> tree.addNode(999L, source.getNode(6L)));

        assertEquals(Arrays.asList(777L, 6L, 7L), ids(source.getPath(7L)));
        assertNull(tree.getNode(6L));
        assertEquals(5, tree.size());
    }

    @Test
    public void duplicateSubtreeIdIsRejectedBeforeAttachingAnything() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        Tree<NodeA<Long>, Long> source = new Tree<>(Arrays.asList(
                new NodeA<>(6L, null, "new-root"), new NodeA<>(3L, 6L, "duplicate")));

        invalid(() -> tree.addNode(1L, source.getNode(6L)));

        assertEquals(Arrays.asList(6L, 3L), ids(source.getPath(3L)));
        assertNull(tree.getNode(6L));
        assertEquals("leaf", tree.getNode(3L).label);
        assertEquals(5, tree.size());
    }

    @Test
    public void publicStructureViewsAreReadOnlyAndTrackMoves() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        List<NodeA<Long>> roots = tree.getRoots();
        List<NodeA<Long>> children = tree.getNode(1L).viewChildren();
        List<NodeA<Long>> siblings = tree.getSiblings(2L);

        readOnly(roots::clear);
        readOnly(children::clear);
        readOnly(siblings::clear);
        readOnly(tree.getSiblings(1L)::clear);
        invalid(() -> tree.addNode(null, new NodeA<Long>()));

        tree.moveNode(2L, null);
        assertEquals(Arrays.asList(1L, 4L, 2L), ids(roots));
        assertTrue(children.isEmpty());
        assertTrue(siblings.isEmpty());
        assertEquals(5, tree.size());
    }

    @Test
    public void movingABranchUpdatesParentsPathsAndKeepsIndexAndNodeIdentity() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        NodeA<Long> branch = tree.getNode(2L);
        NodeA<Long> leaf = tree.getNode(3L);
        List<Long> indexOrder = tree.search(node -> true);
        tree.moveNode(2L, 4L);
        assertSame(branch, tree.getNode(2L));
        assertSame(leaf, branch.viewChildren().get(0));
        assertSame(branch, leaf.getParent());
        assertSame(tree.getNode(4L), branch.getParent());
        assertEquals(Long.valueOf(4), branch.getPid());
        assertFalse(tree.hasChildren(1L));
        assertEquals(Arrays.asList(4L, 2L, 3L), ids(tree.getPath(3L)));
        assertEquals(indexOrder, tree.search(node -> true));
        assertEquals(5, tree.size());
    }

    @Test
    public void movingBetweenRootsAndChildrenMaintainsTheWholeSubtree() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        tree.moveNode(2L, null);
        assertEquals(Arrays.asList(1L, 4L, 2L), ids(tree.getRoots()));
        assertNull(tree.getNode(2L).getPid());
        assertNull(tree.getNode(2L).getParent());
        assertEquals(Arrays.asList(2L, 3L), ids(tree.getPath(3L)));
        tree.moveNode(4L, 2L);
        assertEquals(Arrays.asList(1L, 2L), ids(tree.getRoots()));
        assertEquals(Arrays.asList(3L, 4L), ids(tree.getNode(2L).viewChildren()));
    }

    @Test
    public void invalidMovesDoNotChangeTheTree() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        List<Long> before = ids(tree.toFlat());
        invalid(() -> tree.moveNode(999L, 1L));
        invalid(() -> tree.moveNode(2L, 999L));
        invalid(() -> tree.moveNode(2L, 2L));
        invalid(() -> tree.moveNode(1L, 3L));
        assertEquals(before, ids(tree.toFlat()));
        assertSame(tree.getNode(1L), tree.getNode(2L).getParent());
        assertSame(tree.getNode(2L), tree.getNode(3L).getParent());
    }

    @Test
    public void movingToTheSameParentKeepsSiblingAndRootOrder() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(new NodeA<>(1L, null, "root"),
                new NodeA<>(2L, 1L, "a"), new NodeA<>(3L, 1L, "b"), new NodeA<>(4L, null, "other")));
        tree.moveNode(2L, 1L);
        tree.moveNode(1L, null);
        assertEquals(Arrays.asList(2L, 3L), ids(tree.getNode(1L).viewChildren()));
        assertEquals(Arrays.asList(1L, 4L), ids(tree.getRoots()));
    }

    @Test
    public void movingAnOrphanMakesItReachableWithoutChangingItsId() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        tree.moveNode(5L, 2L);
        assertEquals(Arrays.asList(1L, 2L, 5L), ids(tree.getPath(5L)));
        assertEquals(Arrays.asList(1L, 2L, 3L, 5L, 4L), ids(tree.toFlat()));
        assertEquals(5, tree.size());
    }

    @Test
    public void removingAnOrphansChildDetachesItFromTheIndexedParent() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(new NodeA<>(1L, null, "root"),
                new NodeA<>(5L, 99L, "orphan"), new NodeA<>(6L, 5L, "orphan-child")));
        tree.removeNode(6L);
        assertFalse(tree.hasChildren(5L));
        assertNull(tree.getNode(6L));
        tree.moveNode(5L, 1L);
        assertEquals(Arrays.asList(1L, 5L), ids(tree.toFlat()));
    }

    @Test
    public void movingAndRemovingUsesIdentityWhenNodesHaveCustomEquality() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(new EqualNodeA(1L), new EqualNodeA(2L), new EqualNodeA(3L)));
        tree.moveNode(2L, 3L);
        assertEquals(Arrays.asList(1L, 3L), ids(tree.getRoots()));
        assertSame(tree.getNode(2L), tree.getNode(3L).viewChildren().get(0));
        tree.removeNode(3L);
        assertEquals(Collections.singletonList(1L), ids(tree.getRoots()));
        assertEquals(1, tree.size());
    }

    @Test
    public void pathsIncludeSelfAndStartAtTheHighestKnownAncestor() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        assertEquals(Arrays.asList(1L, 2L, 3L), ids(tree.getPath(3L)));
        assertSame(tree.getNode(1L), tree.getPath(3L).get(0));
        assertEquals(Collections.singletonList(1L), ids(tree.getPath(1L)));
        assertEquals(Collections.singletonList(5L), ids(tree.getPath(5L)));
        assertTrue(tree.getPath(999L).isEmpty());
    }

    @Test
    public void filteringKeepsMatchesAndAncestorsAsIndependentNodeCopies() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        Tree<NodeA<Long>, Long> filtered = tree.filterTree(node -> node.getId() == 3L);
        assertEquals(Arrays.asList(1L, 2L, 3L), ids(filtered.toFlat()));
        assertEquals(3, filtered.size());
        assertNotSame(tree.getNode(1L), filtered.getNode(1L));
        assertSame(filtered.getNode(1L), filtered.getNode(2L).getParent());
        filtered.updateNode(2L, Collections.singletonMap("label", "filtered-only"));
        filtered.removeNode(3L);
        assertEquals("branch", tree.getNode(2L).label);
        assertTrue(tree.hasChildren(2L));
        assertSame(tree.getNode(1L).payload, filtered.getNode(1L).payload);
    }

    @Test
    public void matchingAParentDoesNotAutomaticallyRetainItsChildren() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        Tree<NodeA<Long>, Long> filtered = tree.filterTree(node -> node.getId() == 1L);
        assertEquals(Collections.singletonList(1L), ids(filtered.toFlat()));
        assertFalse(filtered.hasChildren(1L));
        assertEquals(1, filtered.size());
    }

    @Test
    public void filteringPreservesCurrentSiblingOrderAfterMoves() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(new NodeA<>(1L, null, "root"),
                new NodeA<>(2L, 1L, "a"), new NodeA<>(3L, 1L, "b")));
        tree.moveNode(2L, null);
        tree.moveNode(2L, 1L);
        Tree<NodeA<Long>, Long> filtered = tree.filterTree(node -> true);
        assertEquals(Arrays.asList(3L, 2L), ids(filtered.getNode(1L).viewChildren()));
        assertEquals(ids(tree.toFlat()), ids(filtered.toFlat()));
    }

    @Test
    public void filteringHandlesEmptyMatchesAndOrphanBranches() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(Arrays.asList(new NodeA<>(1L, null, "root"),
                new NodeA<>(5L, 99L, "orphan"), new NodeA<>(6L, 5L, "orphan-child")));
        Tree<NodeA<Long>, Long> empty = tree.filterTree(node -> false);
        assertEquals(0, empty.size());
        assertTrue(empty.isEmpty());
        Tree<NodeA<Long>, Long> filtered = tree.filterTree(node -> node.getId() == 6L);
        assertEquals(2, filtered.size());
        assertTrue(filtered.isEmpty());
        assertEquals(Arrays.asList(5L, 6L), ids(filtered.getPath(6L)));
        assertSame(filtered.getNode(5L), filtered.getNode(6L).getParent());
        assertEquals(Long.valueOf(99), filtered.getNode(5L).getPid());
    }

    @Test
    public void filteringReusesTheConfiguredCopierForNodesWithoutANoArgConstructor() {
        NoDefaultNode root = new NoDefaultNode("root");
        NoDefaultNode child = new NoDefaultNode("child", "root");
        Tree<NoDefaultNode, String> tree = new Tree<>(Arrays.asList(root, child), NoDefaultNode::new);
        Tree<NoDefaultNode, String> filtered = tree.filterTree(node -> node.getId().equals("child"));
        assertEquals(2, filtered.size());
        assertNotSame(tree.getNode("root"), filtered.getNode("root"));
        assertSame(filtered.getNode("root"), filtered.getNode("child").getParent());
    }

    @Test
    public void updatesCannotChangeLinkOwnership() {
        Tree<NodeA<Long>, Long> tree = new Tree<>(fixture());
        invalid(() -> tree.updateNode(2L, Collections.singletonMap("linked", false)));

        Tree<NodeA<Long>, Long> target = new Tree<>(Collections.<NodeA<Long>>emptyList());
        target.addNode(null, tree.getNode(2L));
        assertEquals(Arrays.asList(1L, 2L, 3L), ids(tree.getPath(3L)));
        assertEquals(Arrays.asList(2L, 3L), ids(target.getPath(3L)));
    }

    @Test
    public void deepSubtreesSupportAdditionTraversalFilteringAndRemovalWithoutRecursion() {
        int size = 12000;
        List<NodeA<Long>> nodes = new ArrayList<>(size);
        nodes.add(new NodeA<>(0L, null, "root"));
        for (long id = 1; id < size; id++) {
            nodes.add(new NodeA<>(id, id - 1, "child"));
        }
        Tree<NodeA<Long>, Long> source = new Tree<>(nodes);
        Tree<NodeA<Long>, Long> tree = new Tree<>(Collections.<NodeA<Long>>emptyList());
        tree.addNode(null, source.getNode(0L));
        assertEquals(size, tree.size());
        assertEquals(size, tree.getPath((long) size - 1).size());
        assertEquals(size, tree.toFlat().size());
        Tree<NodeA<Long>, Long> filtered = tree.filterTree(node -> node.getId() == size - 1);
        assertEquals(size, filtered.size());
        tree.removeNode(0L);
        assertEquals(0, tree.size());
        assertEquals(size, filtered.toFlat().size());
    }

    private void invalid(Runnable action) {
        try {
            action.run();
            fail("Expected invalid tree operation");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private void readOnly(Runnable action) {
        try {
            action.run();
            fail("Expected read-only structure");
        } catch (UnsupportedOperationException expected) {
            // The backing tree is only mutable through its operations.
        }
    }
}
