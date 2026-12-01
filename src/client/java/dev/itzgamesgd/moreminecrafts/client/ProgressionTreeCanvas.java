package dev.itzgamesgd.moreminecrafts.client;

import dev.itzgamesgd.moreminecrafts.MoreMinecrafts;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionCanvasGeometry;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionNodeLayoutCatalog;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionScreenData;
import dev.itzgamesgd.moreminecrafts.progression.KnowledgeCatalog;
import dev.itzgamesgd.moreminecrafts.progression.ResearchCatalog;
import dev.itzgamesgd.moreminecrafts.progression.ResearchPurchaseRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import dev.itzgamesgd.moreminecrafts.progression.QuestTreeLayout;
import dev.itzgamesgd.moreminecrafts.progression.QuestLevelOfDetail;
import dev.itzgamesgd.moreminecrafts.progression.QuestTooltipPlacement;
import dev.itzgamesgd.moreminecrafts.progression.QuestTreeStructure;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector2i;
import net.minecraft.client.renderer.RenderPipelines;

/** Draws and navigates a single discipline's presentation-only node canvas. */
public final class ProgressionTreeCanvas {
    private static final ClientTooltipPositioner BOUNDED_TOOLTIP_POSITIONER = (screenWidth, screenHeight,
            x, y, tooltipWidth, tooltipHeight) -> new Vector2i(
            clampTooltipOrigin(x + 12, screenWidth, tooltipWidth),
            clampTooltipOrigin(y + 12, screenHeight, tooltipHeight));
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace(
            "textures/gui/advancements/backgrounds/stone.png");
    private static final Identifier OBTAINED_BOX = Identifier.withDefaultNamespace("advancements/box_obtained");
    private static final Identifier UNOBTAINED_BOX = Identifier.withDefaultNamespace("advancements/box_unobtained");
    private static final Identifier OBTAINED_FRAME = Identifier.withDefaultNamespace("advancements/task_frame_obtained");
    private static final Identifier UNOBTAINED_FRAME = Identifier.withDefaultNamespace("advancements/task_frame_unobtained");
    private static final Set<String> REPORTED_MISSING_ICONS = new HashSet<>();

    private static final Map<String, String> QUEST_ICONS = Map.of("xpq.cmb.cave_dwellers", "minecraft:spider_eye",
            "xpq.cmb.bestiary_25", "minecraft:book", "xpq.cmb.habitats_5", "minecraft:slime_ball");

    private final QuestStructurePreview preview;
    private record IndexCard(String chapterId, int x, int y, int width, int height) {}
    private QuestLevelOfDetail.Level level = QuestLevelOfDetail.Level.SUB_BRANCH;
    private final List<IndexCard> indexCards = new ArrayList<>();
    private final List<int[]> labelBoxes = new ArrayList<>();
    private int labelOverflows;
    private final List<String> labelOverflowNotes = new ArrayList<>();
    private int labelCollisions;
    private int labelsCulled;
    private int captionsDrawn;
    private int captionCollisions;
    private int indexOverflows;
    private int markersDrawn;
    private int nodesDrawn;
    private final String screen;
    private final QuestTreeStructure questStructure;
    private final QuestTreeLayout.Result questLayout;
    private final List<ProgressionNodeLayoutCatalog.Node> nodes;
    /** Owner-approved sheet presentation (2026-11-25 pilot); null keeps the existing presentation. */
    private final ResearchSheetScene sheet;
    private final Map<String, ProgressionNodeLayoutCatalog.Node> byId;
    private final double canvasWidth;
    private final double canvasHeight;
    private ProgressionCanvasGeometry.Rect viewport;
    private ProgressionCanvasGeometry.Rect fullViewport;
    private Font lastFont;
    private Map<String, ProgressionScreenData.QuestRow> lastQuestRows;
    private int lastGuiHeight;
    private int gutter;
    private ProgressionCanvasGeometry.Camera camera = new ProgressionCanvasGeometry.Camera(0, 0, 1.0);
    private String selectedId;
    private String hoveredId;
    private String validationHoveredId;
    private int tooltipScroll;
    private int tooltipX, tooltipY, tooltipWidth, tooltipHeight;
    private String pinnedQuestId;
    private String tooltipQuestId;
    private boolean selectionTooltip;
    private boolean validationOwnsPointer;
    private final java.util.Set<String> reportedMissingNames = new HashSet<>();

    public ProgressionTreeCanvas(String screen, String discipline) {
        this(screen, discipline, null, null);
    }

    /** Test-only: renders the proposed structure supplied by the visual-validation harness. */
    ProgressionTreeCanvas(QuestStructurePreview preview) {
        this("quests", "resources", preview, null);
    }

    ProgressionTreeCanvas(QuestTreeStructure validationStructure) {
        this("quests", "resources", null, validationStructure);
    }

    private ProgressionTreeCanvas(String screen, String discipline, QuestStructurePreview preview,
                                  QuestTreeStructure validationStructure) {
        this.preview = preview;
        this.screen = screen;
        if ("quests".equals(screen)) {
            this.questStructure = preview != null ? preview.structure() : validationStructure != null ? validationStructure
                    : dev.itzgamesgd.moreminecrafts.progression.QuestPresentationData.registeredTree();
            List<String> problems = questStructure.validate();
            if (!problems.isEmpty()) throw new IllegalStateException("Invalid quest tree structure: " + problems);
            this.questLayout = QuestTreeLayout.layout(questStructure);
            List<ProgressionNodeLayoutCatalog.Node> questNodes = new ArrayList<>();
            for (var placed : questLayout.nodes()) {
                var chapter = questStructure.chapters().get(placed.laneIndex());
                questNodes.add(new ProgressionNodeLayoutCatalog.Node(placed.id(), "quests", "quest", chapter.id(), chapter.id(),
                        placed.laneIndex(), placed.index(), placed.x(), placed.y(),
                        preview != null ? preview.iconForQuest(placed.id(), placed.chapterId())
                                : dev.itzgamesgd.moreminecrafts.progression.QuestPresentationData.icon(placed.id()),
                        ProgressionNodeLayoutCatalog.FALLBACK_ICON, chapter.titleKey()));
            }
            this.nodes = List.copyOf(questNodes);
            this.sheet = null;
        } else {
            this.questStructure = null;
            this.questLayout = null;
            List<ProgressionNodeLayoutCatalog.Node> loaded = ProgressionNodeLayoutCatalog.load().nodes(screen, discipline);
            ResearchSheetScene scene = ResearchSheetScene.load(screen, discipline);
            if (scene != null && !loaded.isEmpty()
                    && scene.covers(loaded.stream().map(ProgressionNodeLayoutCatalog.Node::id).toList())) {
                // Scene-specific presentation overlay: the manifest coordinates stay untouched.
                loaded = loaded.stream().map(n -> {
                    int[] at = scene.slot(n.id());
                    return new ProgressionNodeLayoutCatalog.Node(n.id(), n.screen(), n.catalog(), n.discipline(), n.branch(),
                            n.branchOrder(), n.nodeOrder(), at[0], at[1], n.iconItemId(), n.fallbackIconItemId(),
                            n.branchTitleKey());
                }).toList();
                this.sheet = scene;
            } else {
                this.sheet = null;
            }
            this.nodes = loaded;
        }
        this.byId = new HashMap<>();
        for (var node : nodes) byId.put(node.id(), node);
        int maxX = nodes.stream().mapToInt(ProgressionNodeLayoutCatalog.Node::x).max().orElse(0);
        int maxY = nodes.stream().mapToInt(ProgressionNodeLayoutCatalog.Node::y).max().orElse(0);
        this.canvasWidth = questLayout != null ? questLayout.width() : sheet != null ? sheet.width() : maxX + 64.0;
        this.canvasHeight = questLayout != null ? questLayout.height() : sheet != null ? sheet.height() : maxY + 64.0;
        this.selectedId = nodes.isEmpty() ? null : nodes.get(0).id();
    }

    public List<ProgressionNodeLayoutCatalog.Node> nodes() { return nodes; }
    public String selectedId() { return selectedId; }
    public String hoveredId() { return hoveredId; }
    public void validationHover(String id) { validationHoveredId = byId.containsKey(id) ? id : null; }
    public ProgressionCanvasGeometry.Camera camera() { return camera; }
    public double canvasWidth() { return canvasWidth; }
    public double canvasHeight() { return canvasHeight; }
    public boolean tooltipContains(double x, double y) { return tooltipContains(x, y, 0); }
    /** The margin lets the pointer cross the small gap between a node and its tooltip. */
    public boolean tooltipContains(double x, double y, int margin) {
        return tooltipWidth > 0 && x >= tooltipX - margin && x < tooltipX + tooltipWidth + margin
                && y >= tooltipY - margin && y < tooltipY + tooltipHeight + margin;
    }
    /** Keyboard focus or a click keeps the selected quest's tooltip open without hovering. */
    public void setSelectionTooltip(boolean value) {
        selectionTooltip = value;
        if (!value && pinnedQuestId == null) tooltipWidth = 0;
    }
    /** True when the centre of the node lies under the currently open tooltip (a click there is swallowed). */
    public boolean nodeUnderTooltip(String id) {
        var node = byId.get(id);
        return node != null && viewport != null && tooltipContains(screenX(node.x()), screenY(node.y()));
    }
    /** Share of the viewport width spanned by the canvas content at the current zoom (initial view fit). */
    public double contentFillRatio() {
        return viewport == null || viewport.width() == 0 ? 0 : canvasWidth * camera.zoom() / viewport.width();
    }
    public void validationZoom(int steps) {
        if (viewport != null) zoomAt(viewport.x() + viewport.width() / 2.0, viewport.y() + viewport.height() / 2.0, steps);
    }
    public int chapterCount() { return questStructure == null ? 0 : questStructure.chapters().size(); }
    public boolean allNodesVisible() {
        if (viewport == null) return false;
        for (var node : nodes) {
            var frame = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
            if (frame.x() < viewport.x() || frame.y() < viewport.y() || frame.right() > viewport.right()
                    || frame.bottom() > viewport.bottom()) return false;
        }
        return true;
    }
    /** Smallest centre-to-centre distance between two nodes in screen pixels (0 for fewer than two nodes). */
    public int minNodeSpacingPx() {
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < nodes.size(); i++) for (int j = i + 1; j < nodes.size(); j++) {
            double dx = screenX(nodes.get(i).x()) - screenX(nodes.get(j).x());
            double dy = screenY(nodes.get(i).y()) - screenY(nodes.get(j).y());
            best = Math.min(best, (int) Math.round(Math.hypot(dx, dy)));
        }
        return best == Integer.MAX_VALUE ? 0 : best;
    }
    /** All visible tooltip text for a quest, joined; validation uses it to reject raw registry ids. */
    public String questTooltipText(ProgressionScreenData.QuestRow quest) {
        StringBuilder text = new StringBuilder();
        for (TooltipRow row : questTooltipRows(quest)) text.append(row.text().getString()).append('\n');
        return text.toString();
    }
    /** True when the open tooltip overlaps no node frame (selected or neighbouring). */
    public boolean tooltipClearsAllNodes() {
        if (tooltipWidth <= 0 || viewport == null) return true;
        for (var node : nodes) {
            var frame = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
            if (tooltipX < frame.right() && tooltipX + tooltipWidth > frame.x()
                    && tooltipY < frame.bottom() && tooltipY + tooltipHeight > frame.y()) return false;
        }
        return true;
    }
    /** Node counts at the current camera: total, intersecting the viewport, partly clipped, and overlapping pairs. */
    public int[] nodeStats() {
        int visible = 0, clipped = 0, overlaps = 0;
        if (viewport == null) return new int[] {nodes.size(), 0, 0, 0};
        List<ProgressionCanvasGeometry.Rect> frames = new ArrayList<>();
        for (var node : nodes) {
            var f = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
            boolean intersects = f.x() < viewport.right() && f.right() > viewport.x() && f.y() < viewport.bottom() && f.bottom() > viewport.y();
            if (!intersects) continue;
            visible++;
            if (f.x() < viewport.x() || f.y() < viewport.y() || f.right() > viewport.right() || f.bottom() > viewport.bottom()) clipped++;
            frames.add(f);
        }
        for (int i = 0; i < frames.size(); i++) for (int j = i + 1; j < frames.size(); j++) {
            var a = frames.get(i);
            var b = frames.get(j);
            if (a.x() < b.right() && a.right() > b.x() && a.y() < b.bottom() && a.bottom() > b.y()) overlaps++;
        }
        return new int[] {nodes.size(), visible, clipped, overlaps};
    }
    /** Validation: centre the camera on a world point at an exact zoom (clamped like a real pan). */
    public void validationViewAt(double worldX, double worldY, double zoom) {
        if (viewport == null) return;
        double z = Math.max(ProgressionCanvasGeometry.MIN_ZOOM, Math.min(ProgressionCanvasGeometry.MAX_ZOOM, zoom));
        camera = new ProgressionCanvasGeometry.Camera(worldX - viewport.width() / (2.0 * z), worldY - viewport.height() / (2.0 * z), z);
        camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
    }
    public void validationFitAll() {
        if (viewport == null) return;
        camera = ProgressionCanvasGeometry.clampPan(ProgressionCanvasGeometry.fitAll(viewport, canvasWidth, canvasHeight),
                viewport, canvasWidth, canvasHeight);
    }
    public String validationLaneCenter(String chapterId) {
        if (questLayout == null) return null;
        for (var lane : questLayout.lanes()) if (lane.chapterId().equals(chapterId))
            return (questLayout.width() / 2.0) + "," + (lane.top() + lane.height() / 2.0);
        return null;
    }
    /** World coordinates under the viewport centre, used to measure zoom drift. */
    public double[] validationCentreWorld() {
        if (viewport == null) return new double[] {0, 0};
        return new double[] {
                ProgressionCanvasGeometry.screenToWorldX(camera, viewport.x(), viewport.x() + viewport.width() / 2.0),
                ProgressionCanvasGeometry.screenToWorldY(camera, viewport.y(), viewport.y() + viewport.height() / 2.0)};
    }
    public boolean selectedNodeInViewport() {
        var node = byId.get(selectedId);
        if (node == null || viewport == null) return false;
        var f = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
        return f.x() >= viewport.x() && f.y() >= viewport.y() && f.right() <= viewport.right() && f.bottom() <= viewport.bottom();
    }
    /** Nodes (other than the open tooltip's own) covered by the open tooltip. */
    public int tooltipCoveredNodes() {
        if (tooltipWidth <= 0 || viewport == null) return 0;
        int covered = 0;
        for (var node : nodes) {
            var f = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
            if (tooltipX < f.right() && tooltipX + tooltipWidth > f.x() && tooltipY < f.bottom() && tooltipY + tooltipHeight > f.y()) covered++;
        }
        return covered;
    }
    /** Validation: id of a node (other than the tooltip's own) whose frame lies under the open tooltip, or null. */
    public String tooltipCoveredNodeId() {
        if (tooltipWidth <= 0 || viewport == null) return null;
        for (var node : nodes) {
            if (node.id().equals(hoveredId)) continue;
            int sx = screenX(node.x()), sy = screenY(node.y());
            if (viewport.contains(sx, sy) && tooltipContains(sx, sy)) return node.id();
        }
        return null;
    }
    /** Validation: the selected node's frame lies under the drawn tooltip. Other nodes under the tooltip are not counted here. */
    public boolean selectedNodeObscured() {
        if (tooltipWidth <= 0 || viewport == null || selectedId == null || !byId.containsKey(selectedId)) return false;
        var f = nodeFrame(byId.get(selectedId));
        return tooltipX < f.right() && tooltipX + tooltipWidth > f.x() && tooltipY < f.bottom() && tooltipY + tooltipHeight > f.y();
    }
    /** Validation: select a node without panning the camera, so the edge placement that follows is exact. */
    public void validationSelectNoFocus(String id) { select(id, false); }
    /** Validation: the node whose centre is nearest the middle of the viewport, or null. */
    public String validationNodeNearestCentre() {
        if (viewport == null) return null;
        double cx = viewport.x() + viewport.width() / 2.0, cy = viewport.y() + viewport.height() / 2.0;
        String best = null; double bestDistance = Double.MAX_VALUE;
        for (var node : nodes) {
            int sx = screenX(node.x()), sy = screenY(node.y());
            if (!viewport.contains(sx, sy)) continue;
            double d = Math.hypot(sx - cx, sy - cy);
            if (d < bestDistance) { bestDistance = d; best = node.id(); }
        }
        return best;
    }
    /** Validation: the other node nearest to {@code id} in world units, or null. */
    public String validationNearestNode(String id) {
        var from = byId.get(id);
        if (from == null) return null;
        String best = null; double bestDistance = Double.MAX_VALUE;
        for (var node : nodes) {
            if (node.id().equals(id)) continue;
            double d = Math.hypot(node.x() - from.x(), node.y() - from.y());
            if (d < bestDistance) { bestDistance = d; best = node.id(); }
        }
        return best;
    }
    /** Validation: a quest whose tooltip, placed by the same geometry the render uses, hides another visible node's centre. */
    public String validationObstructingQuestId() {
        if (!largeGraph() || lastFont == null || lastQuestRows == null || viewport == null) return null;
        for (var node : nodes) {
            var quest = lastQuestRows.get(node.id());
            if (quest == null || !viewport.contains(screenX(node.x()), screenY(node.y()))) continue;
            var sizing = questTooltipSizing(lastFont, quest);
            int[] p = questTooltipPlacement(lastFont, node, sizing, lastGuiHeight);
            for (var other : nodes) {
                if (other.id().equals(node.id())) continue;
                int ox = screenX(other.x()), oy = screenY(other.y());
                if (viewport.contains(ox, oy) && ox >= p[0] && ox < p[0] + sizing.width() && oy >= p[1] && oy < p[1] + p[2]) return node.id();
            }
        }
        return null;
    }
    public int[] tooltipBounds() { return new int[] {tooltipX, tooltipY, tooltipWidth, tooltipHeight}; }
    public ProgressionCanvasGeometry.Rect selectedNodeFrame() {
        var node = byId.get(hoveredId != null ? hoveredId : selectedId);
        return node == null || viewport == null ? null
                : ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
    }
    /** Validation only: pans so the selected node sits {@code inset} px from the given viewport edge. */
    public void validationPlaceSelectedAtEdge(String edge, int inset) {
        var node = byId.get(validationHoveredId != null ? validationHoveredId : selectedId);
        if (node == null || viewport == null) return;
        double zoom = camera.zoom();
        double targetX = viewport.x() + viewport.width() / 2.0, targetY = viewport.y() + viewport.height() / 2.0;
        switch (edge) {
            case "left" -> targetX = viewport.x() + inset;
            case "right" -> targetX = viewport.right() - inset;
            case "top" -> targetY = viewport.y() + inset;
            case "bottom" -> targetY = viewport.bottom() - inset;
            default -> { }
        }
        camera = new ProgressionCanvasGeometry.Camera(node.x() - (targetX - viewport.x()) / zoom,
                node.y() - (targetY - viewport.y()) / zoom, zoom);
    }
    public void validationResetCamera() { if (fullViewport != null) initializeCamera(fullViewport, false); }
    public void scrollTooltip(int amount) { tooltipScroll = Math.max(0, tooltipScroll + amount); }
    public int tooltipScroll() { return tooltipScroll; }
    public boolean tooltipWithinScreen(int width, int height) {
        boolean inViewport = viewport == null || (tooltipX >= viewport.x() && tooltipY >= viewport.y()
                && tooltipX + tooltipWidth <= viewport.right() && tooltipY + tooltipHeight <= viewport.bottom());
        return inViewport && tooltipWidth > 0 && tooltipX >= 0 && tooltipY >= 0
                && tooltipX + tooltipWidth <= width && tooltipY + tooltipHeight <= height;
    }

    /** Width of the screen-space label gutter reserved at the left of a large graph's viewport. */
    static int gutterWidth(int fullWidth) { return Math.max(60, Math.min(112, (int) Math.round(fullWidth * 0.24))) + 8; }

    /** The canvas area proper: a large graph reserves a left gutter for chapter labels so they never cover quest nodes. */
    private ProgressionCanvasGeometry.Rect interior(ProgressionCanvasGeometry.Rect full) {
        fullViewport = full;
        if (!largeGraph()) { gutter = 0; return full; }
        gutter = gutterWidth(full.width());
        return new ProgressionCanvasGeometry.Rect(full.x() + gutter, full.y(), full.width() - gutter, full.height());
    }

    /** The area quest nodes live in (excludes the label gutter). Input and camera maths use this rectangle. */
    public ProgressionCanvasGeometry.Rect viewport() { return viewport; }

    public void initializeCamera(ProgressionCanvasGeometry.Rect full, boolean knowledge) {
        this.viewport = interior(full);
        if (nodes.isEmpty()) return;
        var selected = byId.get(selectedId);
        camera = ProgressionCanvasGeometry.initialCamera(viewport, canvasWidth, canvasHeight,
                selected.x(), selected.y(), knowledge);
        camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
    }

    public void setViewport(ProgressionCanvasGeometry.Rect full) {
        boolean resized = fullViewport == null || fullViewport.width() != full.width() || fullViewport.height() != full.height();
        this.viewport = interior(full);
        if (resized) camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
    }

    public void select(String id, boolean focus) {
        if (!byId.containsKey(id)) return;
        selectedId = id;
        if (focus && viewport != null) {
            var node = byId.get(id);
            camera = ProgressionCanvasGeometry.focusSelected(camera, viewport, node.x(), node.y());
            camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
        }
    }

    public void focusSelected() {
        if (viewport == null || selectedId == null) return;
        var node = byId.get(selectedId);
        camera = ProgressionCanvasGeometry.focusSelected(camera, viewport, node.x(), node.y());
        camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
    }

    public void zoomAt(double mouseX, double mouseY, int steps) {
        if (viewport == null || !viewport.contains(mouseX, mouseY)) return;
        camera = ProgressionCanvasGeometry.zoomAt(camera, viewport, mouseX, mouseY, steps);
        camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
    }

    public void panBy(double dx, double dy) {
        if (viewport == null) return;
        camera = ProgressionCanvasGeometry.clampPan(
                ProgressionCanvasGeometry.panBy(camera, dx, dy), viewport, canvasWidth, canvasHeight);
    }

    public String hitTest(double mouseX, double mouseY) {
        if (viewport == null || !viewport.contains(mouseX, mouseY)) return null;
        if (largeGraph()) {
            if (level == QuestLevelOfDetail.Level.CHAPTER_INDEX || insideLabel(mouseX, mouseY)) return null;
            for (int i = nodes.size() - 1; i >= 0; i--) {
                var node = nodes.get(i);
                int sx = screenX(node.x()), sy = screenY(node.y());
                if (level == QuestLevelOfDetail.Level.SUB_BRANCH) {
                    if (Math.abs(mouseX - sx) <= MARKER_HIT && Math.abs(mouseY - sy) <= MARKER_HIT) return node.id();
                } else {
                    var frame = ProgressionCanvasGeometry.nodeFrameBounds(sx, sy, camera.zoom());
                    if (frame.contains(mouseX, mouseY)) return node.id();
                }
            }
            return null;
        }
        for (int i = nodes.size() - 1; i >= 0; i--) {
            var node = nodes.get(i);
            if (nodeFrame(node).contains(mouseX, mouseY)) return node.id();
        }
        return null;
    }

    public String branchFirst(String branch) {
        return ProgressionCanvasGeometry.branchFirst(points(), branch) == null ? null
                : ProgressionCanvasGeometry.branchFirst(points(), branch).id();
    }

    public String moveFocus(ProgressionCanvasGeometry.Direction direction) {
        var next = ProgressionCanvasGeometry.nearestDirectional(points(), selectedId, direction);
        if (next != null) select(next.id(), true);
        return next == null ? selectedId : next.id();
    }

    public String stepSelection(int delta) {
        var next = ProgressionCanvasGeometry.previousOrNext(points(), selectedId, delta);
        if (next != null) select(next.id(), true);
        return next == null ? selectedId : next.id();
    }

    private List<ProgressionCanvasGeometry.NodePoint> points() {
        return nodes.stream().map(node -> new ProgressionCanvasGeometry.NodePoint(node.id(), node.branch(), node.x(), node.y(),
                node.branchOrder(), node.nodeOrder())).toList();
    }

    public void render(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY,
                       Map<String, ProgressionScreenData.KnowledgeRow> knowledgeRows,
                       Map<String, ProgressionScreenData.ResearchRow> researchRows,
                       Map<String, ProgressionScreenData.QuestRow> questRows) {
        if (viewport == null) return;
        lastFont = font;
        lastQuestRows = questRows;
        lastGuiHeight = graphics.guiHeight();
        if (largeGraph()) level = QuestLevelOfDetail.next(level, camera.zoom());
        if (sheet != null) drawSheetBackdrop(graphics); else drawBackground(graphics);
        if (questLayout != null) drawQuestWorkspaceGrid(graphics);
        graphics.enableScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());
        try {
            if (largeGraph()) drawLargeGraphBase(graphics, font, questRows);
            else if (questLayout != null) { drawQuestLanes(graphics, font, questRows); drawQuestEdges(graphics, questRows); }
            else if (sheet != null) drawSheetBase(graphics, font, researchRows);
            else drawBranches(graphics, font);
            if ("research".equals(screen) && sheet == null) drawPrerequisiteEdges(graphics, researchRows);
            // A validation run that owns the pointer must not depend on where the real cursor happens to rest.
            double pointerX = validationOwnsPointer ? -1 : mouseX, pointerY = validationOwnsPointer ? -1 : mouseY;
            String nodeHit = validationHoveredId != null ? validationHoveredId : hitTest(pointerX, pointerY);
            if (nodeHit != null && questRows.containsKey(nodeHit)) pinnedQuestId = nodeHit;
            else if (!tooltipContains(pointerX, pointerY, 8)) pinnedQuestId = null;
            hoveredId = "quests".equals(screen) ? (pinnedQuestId != null ? pinnedQuestId : selectionTooltip ? selectedId : null) : nodeHit;
            if (largeGraph()) {
                drawLargeNodes(graphics, font, questRows);
                drawLargeOverlays(graphics, font, questRows);
            } else for (var node : nodes) {
                var knowledge = knowledgeRows.get(node.id());
                var research = researchRows.get(node.id());
                if (sheet != null) drawSheetNode(graphics, node, knowledge, research, node.id().equals(selectedId),
                        node.id().equals(hoveredId));
                else drawNode(graphics, font, node, knowledge, research, questRows.get(node.id()),
                        node.id().equals(selectedId), node.id().equals(hoveredId));
            }
        } finally {
            graphics.disableScissor();
        }
        if (largeGraph()) drawScreenSpaceLabels(graphics, font, questRows);
        if (hoveredId == null) tooltipWidth = 0; // an undrawn tooltip must not keep swallowing clicks and scrolls
        if (hoveredId != null) {
            if ("quests".equals(screen)) {
                drawQuestTooltip(graphics, font, byId.get(hoveredId), questRows.get(hoveredId));
                return;
            }
            List<ClientTooltipComponent> tooltip = tooltip(font, byId.get(hoveredId),
                    knowledgeRows.get(hoveredId), researchRows.get(hoveredId), graphics.guiWidth());
            if (!tooltip.isEmpty()) {
                int tooltipX = validationHoveredId == null ? mouseX : screenX(byId.get(hoveredId).x());
                int tooltipY = validationHoveredId == null ? mouseY : screenY(byId.get(hoveredId).y());
                graphics.tooltip(font, tooltip, tooltipX, tooltipY, BOUNDED_TOOLTIP_POSITIONER, null, false);
            }
        }
    }

    private static final int MARKER_HIT = 6;
    private static final int MARKER_SIZE = 6;
    private static final int INDEX_GAP = 4;
    private static final int INDEX_PAD = 6;

    /** True for graphs above the production size: semantic zoom, sub-branch rows and sticky labels apply. */
    public boolean largeGraph() { return questLayout != null && questLayout.large(); }
    public QuestLevelOfDetail.Level level() { return level; }
    /** Validation: centre of a chapter card in screen pixels at the chapter-index level, or null. */
    public int[] validationChapterCardCentre(String chapterId) {
        for (var card : indexCards) if (card.chapterId().equals(chapterId))
            return new int[] {card.x() + card.width() / 2, card.y() + card.height() / 2};
        return null;
    }
    /** Validation: true while a tooltip is drawn (its hit rectangle is live). */
    public boolean tooltipVisible() { return tooltipWidth > 0 && hoveredId != null; }
    public double zoom() { return camera.zoom(); }
    /** Validation only: ignore the real cursor for hover and tooltip state while a scripted run drives the canvas. */
    public void validationOwnPointer(boolean owns) { validationOwnsPointer = owns; }
    /** Validation: a canvas point that is neither a node, nor inside the open tooltip, nor inside a chapter label. */
    public int[] validationEmptyPoint() {
        if (viewport == null) return null;
        for (int y = viewport.y() + 4; y < viewport.bottom() - 4; y += 6) {
            for (int x = viewport.x() + 4; x < viewport.right() - 4; x += 6) {
                if (hitTest(x, y) == null && !tooltipContains(x, y) && !insideLabel(x, y)) return new int[] {x, y};
            }
        }
        return null;
    }

    /** Screen rectangle of a chapter card, or null. Chapter cards exist only at the chapter-index level. */
    public String chapterCardAt(double mouseX, double mouseY) {
        if (!largeGraph() || level != QuestLevelOfDetail.Level.CHAPTER_INDEX) return null;
        for (var card : indexCards) {
            if (mouseX >= card.x() && mouseX < card.x() + card.width() && mouseY >= card.y() && mouseY < card.y() + card.height())
                return card.chapterId();
        }
        return null;
    }

    /** Focuses a chapter from the index: centres its lane at a sub-branch zoom. */
    public void focusChapter(String chapterId) {
        if (viewport == null || questLayout == null) return;
        for (var lane : questLayout.lanes()) {
            if (!lane.chapterId().equals(chapterId)) continue;
            double zoom = QuestLevelOfDetail.focusZoom(QuestLevelOfDetail.Level.SUB_BRANCH);
            camera = new ProgressionCanvasGeometry.Camera(questLayout.width() / 2.0 - viewport.width() / (2.0 * zoom),
                    lane.top() + lane.height() / 2.0 - viewport.height() / (2.0 * zoom), zoom);
            camera = ProgressionCanvasGeometry.clampPan(camera, viewport, canvasWidth, canvasHeight);
            level = QuestLevelOfDetail.next(level, camera.zoom());
            return;
        }
    }

    private boolean insideLabel(double x, double y) {
        for (int[] box : labelBoxes) if (x >= box[0] && x < box[0] + box[2] && y >= box[1] && y < box[1] + box[3]) return true;
        return false;
    }

    private Component subTitleFor(QuestTreeLayout.SubBranchBounds sub) {
        Component override = preview == null ? null : preview.subTitle(sub.id());
        return override != null ? override : Component.translatable(sub.titleKey());
    }

    private int chapterDone(String chapterId, Map<String, ProgressionScreenData.QuestRow> questRows) {
        int done = 0;
        for (var placed : questLayout.nodes()) {
            if (!placed.chapterId().equals(chapterId)) continue;
            var row = questRows.get(placed.id());
            if (row != null && row.complete()) done++;
        }
        return done;
    }

    private int chapterCount(String chapterId) {
        int count = 0;
        for (var placed : questLayout.nodes()) if (placed.chapterId().equals(chapterId)) count++;
        return count;
    }

    /** Lanes and, at sub-branch and quest levels, sub-branch boxes and quest edges. Chapter index draws lanes faintly. */
    private void drawLargeGraphBase(GuiGraphicsExtractor graphics, Font font,
                                    Map<String, ProgressionScreenData.QuestRow> questRows) {
        for (var lane : questLayout.lanes()) {
            int top = screenY(lane.top()), bottom = screenY(lane.bottom());
            if (bottom < viewport.y() || top > viewport.bottom()) continue;
            int tint = level == QuestLevelOfDetail.Level.CHAPTER_INDEX ? 0x22000000 : 0x3A000000;
            graphics.fill(viewport.x(), top, viewport.right(), bottom, tint);
            graphics.fill(viewport.x(), top, viewport.right(), top + 1, 0xFF7A6840);
            graphics.fill(viewport.x(), bottom - 1, viewport.right(), bottom, 0xFF7A6840);
        }
        if (level == QuestLevelOfDetail.Level.CHAPTER_INDEX) return;
        for (var sub : questLayout.subBranches()) {
            int left = screenX(sub.x()), top = screenY(sub.y()), right = screenX(sub.right()), bottom = screenY(sub.bottom());
            if (right < viewport.x() || left > viewport.right() || bottom < viewport.y() || top > viewport.bottom()) continue;
            graphics.fill(left, top, right, bottom, 0x22000000);
            graphics.fill(left, top, left + 1, bottom, 0x66C8A951);
        }
        if (level == QuestLevelOfDetail.Level.QUEST) drawQuestEdges(graphics, questRows);
    }

    private void drawLargeNodes(GuiGraphicsExtractor graphics, Font font,
                                Map<String, ProgressionScreenData.QuestRow> questRows) {
        nodesDrawn = 0;
        markersDrawn = 0;
        if (level == QuestLevelOfDetail.Level.CHAPTER_INDEX) return;
        for (var node : nodes) {
            int sx = screenX(node.x()), sy = screenY(node.y());
            if (sx < viewport.x() - 16 || sx > viewport.right() + 16 || sy < viewport.y() - 16 || sy > viewport.bottom() + 16) continue;
            var quest = questRows.get(node.id());
            boolean selected = node.id().equals(selectedId);
            if (level == QuestLevelOfDetail.Level.SUB_BRANCH) {
                String status = preview == null ? "NOW" : preview.statusOf(node.id());
                boolean complete = quest != null && quest.complete();
                boolean locked = preview == null && quest != null && !quest.claimed()
                        && ProgressionClientApi.questLock(node.id()) != dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.NONE;
                int fill = quest != null && quest.claimed() ? 0xFF55CC88 : complete ? (locked ? 0xFF8A7A5A : 0xFFD8B04C) : "FUTURE".equals(status) ? 0xFF4A463E : 0xFF9C968A;
                int half = MARKER_SIZE / 2;
                graphics.fill(sx - half, sy - half, sx + half, sy + half, fill);
                if ("VERIFY".equals(status)) graphics.outline(sx - half - 1, sy - half - 1, MARKER_SIZE + 2, MARKER_SIZE + 2, 0xFFC8A040);
                if (selected) graphics.outline(sx - half - 2, sy - half - 2, MARKER_SIZE + 4, MARKER_SIZE + 4, 0xFFFFFFFF);
                markersDrawn++;
            } else {
                drawNode(graphics, font, node, null, null, quest, selected, node.id().equals(hoveredId));
                nodesDrawn++;
            }
        }
    }

    /** Captions, sticky chapter labels and the chapter index. All in screen space, so they do not scale with zoom. */
    private void drawLargeOverlays(GuiGraphicsExtractor graphics, Font font,
                                   Map<String, ProgressionScreenData.QuestRow> questRows) {
        labelBoxes.clear();
        labelOverflowNotes.clear();
        indexCards.clear();
        labelOverflows = 0;
        labelCollisions = 0;
        labelsCulled = 0;
        captionsDrawn = 0;
        captionCollisions = 0;
        indexOverflows = 0;
        if (level == QuestLevelOfDetail.Level.CHAPTER_INDEX) return;
        List<int[]> captionBoxes = new ArrayList<>();
        for (var sub : questLayout.subBranches()) {
            int sx = screenX(sub.x()) + 6, sy = screenY(sub.y()) + 3;
            if (sy + font.lineHeight < viewport.y() || sy > viewport.bottom()) continue;
            if (sx > viewport.right() || screenX(sub.right()) < viewport.x()) continue;
            Component caption = subTitleFor(sub);
            int width = font.width(caption);
            sx = captionX(sub, width);
            int[] box = {sx, sy, width, font.lineHeight};
            for (int[] other : captionBoxes) if (overlaps(box, other)) captionCollisions++;
            // A caption must stay clear of the first row of markers beneath it.
            int firstRowTop = screenY(sub.firstRowY()) - (level == QuestLevelOfDetail.Level.SUB_BRANCH ? MARKER_SIZE / 2 : 13);
            if (sy + font.lineHeight > firstRowTop) captionCollisions++;
            captionBoxes.add(box);
            graphics.text(font, caption, sx, sy, 0xFFC9C0A4, false);
            captionsDrawn++;
        }
    }

    /**
     * Left edge of a caption. A sub-branch that starts left of the viewport slides its caption into view, but never past
     * the sub-branch's own right edge, so the text is readable at every pan position.
     */
    private int captionX(QuestTreeLayout.SubBranchBounds sub, int width) {
        int sx = screenX(sub.x()) + 6;
        return Math.max(sx, Math.min(Math.max(sx, viewport.x() + 4), screenX(sub.right()) - 4 - width));
    }

    /** Chapter labels (or the chapter index) live in screen space, in the gutter beside the canvas. */
    private void drawScreenSpaceLabels(GuiGraphicsExtractor graphics, Font font,
                                       Map<String, ProgressionScreenData.QuestRow> questRows) {
        if (level == QuestLevelOfDetail.Level.CHAPTER_INDEX) { drawChapterIndex(graphics, font, questRows); return; }
        for (var lane : questLayout.lanes()) drawStickyLabel(graphics, font, lane, questRows);
    }

    private void drawStickyLabel(GuiGraphicsExtractor graphics, Font font, QuestTreeLayout.Lane lane,
                                 Map<String, ProgressionScreenData.QuestRow> questRows) {
        int visTop = Math.max(viewport.y(), screenY(lane.top()));
        int visBottom = Math.min(viewport.bottom(), screenY(lane.bottom()));
        if (visBottom - visTop < 12) { labelsCulled++; return; }
        int width = gutter - 8;
        int textWidth = width - 8;
        var titleLines = font.split(chapterTitle(lane.titleKey()), textWidth);
        var progressLines = font.split(Component.translatable("moreminecrafts.ui.quest.chapter.progress",
                chapterDone(lane.chapterId(), questRows), chapterCount(lane.chapterId())), textWidth);
        int lineHeight = font.lineHeight + 1;
        int blockHeight = (titleLines.size() + progressLines.size()) * lineHeight + 4;
        if (blockHeight > visBottom - visTop) {
            labelOverflows++;
            labelOverflowNotes.add(lane.chapterId() + " visible=" + (visBottom - visTop) + " block=" + blockHeight
                    + (screenY(lane.top()) < viewport.y() ? " cut_top" : "") + (screenY(lane.bottom()) > viewport.bottom() ? " cut_bottom" : ""));
        }
        int x = fullViewport.x() + 4;
        int y = (visTop + visBottom) / 2 - blockHeight / 2;
        y = Math.max(viewport.y() + 2, Math.min(y, viewport.bottom() - blockHeight - 2));
        int[] box = {x - 2, y - 2, width + 4, blockHeight + 4};
        for (int[] other : labelBoxes) if (overlaps(box, other)) labelCollisions++;
        labelBoxes.add(box);
        graphics.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], 0xD8140F08);
        graphics.fill(box[0], box[1], box[0] + 2, box[1] + box[3], 0xFFC8A951);
        int lineY = y;
        for (var line : titleLines) { graphics.text(font, line, x + 4, lineY, 0xFFF2D58A, false); lineY += lineHeight; }
        for (var line : progressLines) { graphics.text(font, line, x + 4, lineY, 0xFFB8B4AA, false); lineY += lineHeight; }
    }

    private void drawChapterIndex(GuiGraphicsExtractor graphics, Font font,
                                  Map<String, ProgressionScreenData.QuestRow> questRows) {
        var area = fullViewport;
        int lanesCount = questLayout.lanes().size();
        int columns = area.width() >= 300 ? 3 : 2;
        int rows = Math.max(1, (lanesCount + columns - 1) / columns);
        int pad = INDEX_PAD, gap = INDEX_GAP;
        int cardWidth = (area.width() - pad * 2 - gap * (columns - 1)) / columns;
        // Each row is as tall as its longest wrapped title, so no chapter name is ever cut off.
        List<List<net.minecraft.util.FormattedCharSequence>> wrapped = new ArrayList<>();
        int[] rowHeight = new int[rows];
        for (int i = 0; i < lanesCount; i++) {
            var lines = font.split(chapterTitle(questLayout.lanes().get(i).titleKey()), cardWidth - 10);
            wrapped.add(lines);
            rowHeight[i / columns] = Math.max(rowHeight[i / columns], lines.size() * (font.lineHeight + 1) + font.lineHeight + 4);
        }
        int total = pad * 2 + gap * (rows - 1);
        for (int h : rowHeight) total += h;
        if (total > area.height()) { pad = 3; gap = 2; }
        int[] rowTop = new int[rows];
        int cursor = area.y() + pad;
        for (int r = 0; r < rows; r++) { rowTop[r] = cursor; cursor += rowHeight[r] + gap; }
        for (int i = 0; i < lanesCount; i++) {
            var lane = questLayout.lanes().get(i);
            int x = area.x() + pad + (i % columns) * (cardWidth + gap);
            int y = rowTop[i / columns];
            int cardHeight = Math.min(rowHeight[i / columns], area.bottom() - pad - y);
            if (cardHeight < rowHeight[i / columns]) indexOverflows++;
            if (cardHeight <= 0) continue;
            graphics.fill(x, y, x + cardWidth, y + cardHeight, 0xE6140F08);
            graphics.fill(x, y, x + 2, y + cardHeight, 0xFFC8A951);
            var titleLines = wrapped.get(i);
            String progress = Component.translatable("moreminecrafts.ui.quest.chapter.progress",
                    chapterDone(lane.chapterId(), questRows), lane.nodeCount()).getString();
            int lineY = y + 3;
            for (var line : titleLines) { graphics.text(font, line, x + 6, lineY, 0xFFF2D58A, false); lineY += font.lineHeight + 1; }
            graphics.text(font, progress, x + 6, lineY, 0xFFB8B4AA, false);
            indexCards.add(new IndexCard(lane.chapterId(), x, y, cardWidth, cardHeight));
        }
    }

    private static boolean overlaps(int[] a, int[] b) {
        return a[0] < b[0] + b[2] && a[0] + a[2] > b[0] && a[1] < b[1] + b[3] && a[1] + a[3] > b[1];
    }

    /** Screen-space layout metrics for the validation harness. */
    /** Validation: one line per chapter label taller than its visible lane band, with whether the lane is cut by the viewport. */
    public String labelOverflowNotes() { return String.join("; ", labelOverflowNotes); }
    public int[] largeGraphMetrics() {
        return new int[] {labelOverflows, labelCollisions, labelsCulled, captionsDrawn, captionCollisions,
                indexOverflows, markersDrawn, nodesDrawn, indexCards.size(), labelBoxes.size()};
    }

    /** Overlapping node frames at the current level and camera (quest level uses real frames, sub level uses markers). */
    public int overlappingFrames() {
        if (!largeGraph() || level == QuestLevelOfDetail.Level.CHAPTER_INDEX) return 0;
        List<int[]> boxes = new ArrayList<>();
        for (var node : nodes) {
            int sx = screenX(node.x()), sy = screenY(node.y());
            if (level == QuestLevelOfDetail.Level.SUB_BRANCH) {
                boxes.add(new int[] {sx - MARKER_SIZE / 2, sy - MARKER_SIZE / 2, MARKER_SIZE, MARKER_SIZE});
            } else {
                var f = ProgressionCanvasGeometry.nodeFrameBounds(sx, sy, camera.zoom());
                boxes.add(new int[] {f.x(), f.y(), f.width(), f.height()});
            }
        }
        int pairs = 0;
        for (int i = 0; i < boxes.size(); i++) for (int j = i + 1; j < boxes.size(); j++) if (overlaps(boxes.get(i), boxes.get(j))) pairs++;
        return pairs;
    }

    private void drawBackground(GuiGraphicsExtractor graphics) {
        var area = fullViewport != null ? fullViewport : viewport;
        for (int y = area.y(); y < area.bottom(); y += 16) for (int x = area.x(); x < area.right(); x += 16) {
            int width = Math.min(16, area.right() - x), height = Math.min(16, area.bottom() - y);
            graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0, 0, width, height, 16, 16, 16, 16);
        }
    }

    /** Faint workspace grid (world units) so panning and zooming read as movement over a larger canvas. */
    private void drawQuestWorkspaceGrid(GuiGraphicsExtractor graphics) {
        var area = fullViewport != null ? fullViewport : viewport;
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), 0x66000000);
        double cell = 32 * camera.zoom();
        if (cell < 12) return;
        int firstX = (int) Math.floor(ProgressionCanvasGeometry.screenToWorldX(camera, viewport.x(), viewport.x()) / 32.0);
        int lastX = (int) Math.ceil(ProgressionCanvasGeometry.screenToWorldX(camera, viewport.x(), viewport.right()) / 32.0);
        int firstY = (int) Math.floor(ProgressionCanvasGeometry.screenToWorldY(camera, viewport.y(), viewport.y()) / 32.0);
        int lastY = (int) Math.ceil(ProgressionCanvasGeometry.screenToWorldY(camera, viewport.y(), viewport.bottom()) / 32.0);
        for (int gx = firstX; gx <= lastX; gx++) {
            int x = screenX(gx * 32.0);
            if (x >= viewport.x() && x < viewport.right()) graphics.fill(x, viewport.y(), x + 1, viewport.bottom(), 0x14FFFFFF);
        }
        for (int gy = firstY; gy <= lastY; gy++) {
            int y = screenY(gy * 32.0);
            if (y >= viewport.y() && y < viewport.bottom()) graphics.fill(viewport.x(), y, viewport.right(), y + 1, 0x14FFFFFF);
        }
    }

    /** Chapter lanes: a band that continues past the viewport edges and a label gutter at the lane start. */
    private Component chapterTitle(String key) {
        Component override = preview == null ? null : preview.chapterTitle(key);
        return override != null ? override : Component.translatable(key);
    }

    private Component questTitle(ProgressionScreenData.QuestRow quest) {
        Component override = preview == null ? null : preview.questTitle(quest.id());
        return override != null ? override : Component.translatable(quest.titleKey());
    }

    private void drawQuestLanes(GuiGraphicsExtractor graphics, Font font,
                                Map<String, ProgressionScreenData.QuestRow> questRows) {
        int gutterLeft = screenX(0), gutterRight = screenX(QuestTreeLayout.GUTTER);
        for (var lane : questLayout.lanes()) {
            int top = screenY(lane.top()), bottom = screenY(lane.bottom());
            graphics.fill(viewport.x(), top, viewport.right(), bottom, 0x3A000000);
            graphics.fill(viewport.x(), top, viewport.right(), top + 1, 0xFF7A6840);
            graphics.fill(viewport.x(), bottom - 1, viewport.right(), bottom, 0xFF7A6840);
            graphics.fill(gutterLeft, top, gutterRight, bottom, 0xA0140F08);
            graphics.fill(gutterRight - 2, top, gutterRight, bottom, 0xFFC8A951);
            int done = 0;
            for (var placed : questLayout.nodes()) {
                var row = questRows.get(placed.id());
                if (placed.chapterId().equals(lane.chapterId()) && row != null && row.complete()) done++;
            }
            if (preview != null) drawPreviewSubBranches(graphics, font, lane);
            int labelWidth = gutterRight - gutterLeft - 14;
            if (labelWidth < 24) continue;
            String title = chapterTitle(lane.titleKey()).getString();
            if (font.width(title) > labelWidth) title = font.plainSubstrByWidth(title, Math.max(0, labelWidth - 8)) + "…";
            String progress = Component.translatable("moreminecrafts.ui.quest.chapter.progress", done, lane.nodeCount()).getString();
            int centerX = (gutterLeft + gutterRight) / 2, centerY = (top + bottom) / 2;
            graphics.enableScissor(gutterLeft, top, gutterRight, bottom);
            try {
                graphics.text(font, title, centerX - font.width(title) / 2, centerY - 11, 0xFFF2D58A, true);
                graphics.text(font, progress, centerX - font.width(progress) / 2, centerY + 2, 0xFFB8B4AA, false);
            } finally { graphics.disableScissor(); }
        }
    }

    /** Preview only: a divider and caption where a new sub-branch starts inside a lane. */
    private void drawPreviewSubBranches(GuiGraphicsExtractor graphics, Font font, QuestTreeLayout.Lane lane) {
        if (camera.zoom() < 0.45) return;
        String previous = null;
        int half = ProgressionCanvasGeometry.nodeFrameSize(camera.zoom()) / 2;
        for (var placed : questLayout.nodes()) {
            if (!placed.chapterId().equals(lane.chapterId())) continue;
            String sub = preview.subOf(placed.id());
            if (!sub.equals(previous)) {
                previous = sub;
                int x = screenX(placed.x()) - half, y = screenY(placed.y()) - half;
                String caption = font.plainSubstrByWidth(preview.subTitle(sub).getString(), Math.max(20, (int) (QuestTreeLayout.NODE_SPACING * 2.6 * camera.zoom())));
                graphics.fill(x - 3, y - 12, x - 2, y + 2 * half + 4, 0x66C8A951);
                graphics.text(font, caption, x, y - 11, 0xFFB8B08A, false);
            }
        }
    }

    /** Draws the explicit dependency edges of the structure (parent to child); none exist in the current slice. */
    private void drawQuestEdges(GuiGraphicsExtractor graphics, Map<String, ProgressionScreenData.QuestRow> questRows) {
        for (var edge : questStructure.edges()) {
            var parent = byId.get(edge.parentId());
            var child = byId.get(edge.childId());
            if (parent == null || child == null) continue;
            var row = questRows.get(edge.parentId());
            int color = row != null && row.complete() ? 0xFFE0B84C : 0xFF756D5E;
            int startX = screenX(parent.x()), startY = screenY(parent.y());
            int endX = screenX(child.x()), endY = screenY(child.y());
            int bendX = startX + (endX - startX) / 2;
            graphics.fill(Math.min(startX, bendX), startY - 1, Math.max(startX, bendX) + 1, startY + 1, color);
            graphics.fill(bendX - 1, Math.min(startY, endY), bendX + 1, Math.max(startY, endY) + 1, color);
            graphics.fill(Math.min(bendX, endX), endY - 1, Math.max(bendX, endX) + 1, endY + 1, color);
        }
    }

    private void drawBranches(GuiGraphicsExtractor graphics, Font font) {
        Map<Integer, List<ProgressionNodeLayoutCatalog.Node>> branches = new java.util.TreeMap<>();
        for (var node : nodes) branches.computeIfAbsent(node.branchOrder(), ignored -> new ArrayList<>()).add(node);
        double zoom = camera.zoom();
        for (var entry : branches.entrySet()) {
            List<ProgressionNodeLayoutCatalog.Node> branch = entry.getValue();
            branch.sort(java.util.Comparator.comparingInt(ProgressionNodeLayoutCatalog.Node::nodeOrder));
            int firstY = screenY(branch.get(0).y());
            int lastY = screenY(branch.get(branch.size() - 1).y());
            int spineX = screenX(64 + 192 * entry.getKey() - 40);
            graphics.fill(spineX, Math.min(firstY, lastY), spineX + 2, Math.max(firstY + 1, lastY + 1), 0xFF756D5E);
            for (var node : branch) {
                int centerY = screenY(node.y());
                int left = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), centerY, zoom).x();
                graphics.fill(Math.min(spineX, left), centerY - 1, Math.max(spineX, left), centerY + 1, 0xFF756D5E);
            }
            var sample = branch.get(0);
            String label = Component.translatable(sample.branchTitleKey()).getString();
            int labelWidth = Math.min(176, (int) Math.floor(192 * zoom) - 12);
            if (labelWidth < 36) continue;
            if (font.width(label) > labelWidth - 8) label = font.plainSubstrByWidth(label, labelWidth - 12) + "…";
            int labelCenterX = screenX(64 + 192 * sample.branchOrder() - 40);
            int labelX = labelCenterX - labelWidth / 2;
            int labelY = screenY(20);
            graphics.fill(labelX - 2, labelY - 2, labelX + labelWidth + 2, labelY + 14, 0xB522211F);
            graphics.text(font, label, labelX, labelY, 0xFFE0D9C7, false);
        }
    }

    /** Draws the authoritative research graph; branch columns are only visual grouping. */
    private void drawPrerequisiteEdges(GuiGraphicsExtractor graphics,
            Map<String, ProgressionScreenData.ResearchRow> researchRows) {
        for (var row : researchRows.values()) {
            var child = byId.get(row.id());
            if (child == null) continue;
            for (String prerequisiteId : row.prerequisiteResearch()) {
                var parent = byId.get(prerequisiteId);
                if (parent == null) continue;
                int startX = screenX(parent.x());
                int startY = screenY(parent.y());
                int endX = screenX(child.x());
                int endY = screenY(child.y());
                int bendX = startX + (endX - startX) / 2;
                drawHorizontal(graphics, startX, bendX, startY);
                drawVertical(graphics, bendX, startY, endY);
                drawHorizontal(graphics, bendX, endX, endY);
            }
        }
    }

    /** Screen-space node frame: the approved sheet frame (32 GUI px at zoom 1) or the vanilla advancement frame. */
    private ProgressionCanvasGeometry.Rect nodeFrame(ProgressionNodeLayoutCatalog.Node node) {
        int sx = screenX(node.x()), sy = screenY(node.y());
        if (sheet == null) return ProgressionCanvasGeometry.nodeFrameBounds(sx, sy, camera.zoom());
        int size = Math.max(10, (int) Math.round(sheet.nodeGui() * camera.zoom()));
        return new ProgressionCanvasGeometry.Rect(sx - size / 2, sy - size / 2, size, size);
    }

    /** True when this canvas uses an owner-approved research sheet scene. */
    public boolean sheetScene() { return sheet != null; }

    private void drawSheetBackdrop(GuiGraphicsExtractor graphics) {
        var area = fullViewport != null ? fullViewport : viewport;
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), 0xFF0E0C14);
    }

    private void drawSheetBase(GuiGraphicsExtractor graphics, Font font,
                               Map<String, ProgressionScreenData.ResearchRow> researchRows) {
        int x0 = screenX(0), y0 = screenY(0), x1 = screenX(sheet.width()), y1 = screenY(sheet.height());
        graphics.blit(RenderPipelines.GUI_TEXTURED, sheet.texture(), x0, y0, 0, 0, x1 - x0, y1 - y0,
                sheet.artWidth(), sheet.artHeight(), sheet.artWidth(), sheet.artHeight());
        double zoom = camera.zoom();
        int thickness = Math.max(1, (int) Math.round(2 * zoom));
        for (var route : sheet.routes()) {
            var parent = researchRows.get(route.from());
            boolean on = parent != null && parent.level() > 0;
            int hi = on ? 0xFFF2C85C : 0xFF5C5864, lo = on ? 0xFF92641E : 0xFF1E1C24;
            int[][] p = route.points();
            for (int i = 0; i + 1 < p.length; i++)
                drawSheetSegment(graphics, screenX(p[i][0]), screenY(p[i][1]), screenX(p[i + 1][0]), screenY(p[i + 1][1]),
                        thickness, hi, lo);
        }
        var selectedNode = selectedId == null ? null : byId.get(selectedId);
        String selectedBranch = selectedNode == null ? "" : selectedNode.branch();
        for (var banner : sheet.banners()) {
            int bx = screenX(banner.x()), by = screenY(banner.y());
            int bw = screenX(banner.x() + banner.width()) - bx, bh = screenY(banner.y() + banner.height()) - by;
            String kind = banner.branch().equals(selectedBranch) ? "banner_highlight" : "banner_normal";
            ResearchSheetScene.nineSlice(graphics, ResearchSheetScene.kit(kind), 96, 28, 24,
                    (int) Math.round(12 * zoom), bx, by, bw, bh, false);
            if (zoom < 0.5) continue;
            String key = nodes.stream().filter(n -> n.branch().equals(banner.branch())).map(ProgressionNodeLayoutCatalog.Node::branchTitleKey)
                    .findFirst().orElse(null);
            if (key == null) continue;
            String label = Component.translatable(key).getString();
            int room = banner.width() - 18;
            if (font.width(label) > room) label = font.plainSubstrByWidth(label, Math.max(0, room - font.width("…"))) + "…";
            float z = (float) zoom;
            graphics.pose().pushMatrix();
            graphics.pose().translate(bx, by + (bh - 8 * z) / 2.0F);
            graphics.pose().scale(z, z);
            // centred in the banner: local units are scaled by z, so the banner width is divided by z
            graphics.text(font, label, (int) Math.round((bw / z - font.width(label)) / 2.0), 0, 0xFFECE0C4, true);
            graphics.pose().popMatrix();
        }
    }

    private static void drawSheetSegment(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1,
                                         int thickness, int hi, int lo) {
        int half = thickness / 2;
        if (y0 == y1) {
            int a = Math.min(x0, x1) - half, b = Math.max(x0, x1) + thickness - half;
            graphics.fill(a, y0 - half, b, y0 - half + thickness, hi);
            if (thickness >= 2) graphics.fill(a, y0 - half + thickness / 2, b, y0 - half + thickness, lo);
        } else {
            int a = Math.min(y0, y1) - half, b = Math.max(y0, y1) + thickness - half;
            graphics.fill(x0 - half, a, x0 - half + thickness, b, hi);
            if (thickness >= 2) graphics.fill(x0 - half + thickness / 2, a, x0 - half + thickness, b, lo);
        }
    }

    private void drawSheetNode(GuiGraphicsExtractor graphics, ProgressionNodeLayoutCatalog.Node node,
                               ProgressionScreenData.KnowledgeRow knowledge,
                               ProgressionScreenData.ResearchRow research, boolean selected, boolean hovered) {
        var frame = nodeFrame(node);
        int cx = screenX(node.x()), cy = screenY(node.y());
        double zoom = camera.zoom();
        String state;
        // Knowledge scenes use only locked / owned frames (no prerequisite edges, no purchase).
        if ("knowledge".equals(screen)) state = knowledge != null && knowledge.unlocked() ? "owned" : "locked";
        else if (research == null) state = "locked";
        else if (research.level() > 0 && research.level() >= research.maximumLevel()) state = "maxed";
        else if (research.level() > 0) state = "owned";
        else if (research.prerequisitesDefined() && research.availability() == ResearchPurchaseRules.Result.PURCHASED) state = "available";
        else state = "locked";
        int nodeGui = sheet.nodeGui();
        if (hovered) {
            int halo = (int) Math.round(nodeGui * 1.25 * zoom);
            blitKit(graphics, "node_hover", cx - halo / 2, cy - halo / 2, halo, 80);
        }
        blitKit(graphics, "node_" + state + sheet.kitSuffix(), frame.x(), frame.y(), frame.width(), 2 * nodeGui);
        int iconSize = Math.max(8, (int) Math.round(nodeGui / 2.0 * zoom));
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(iconSize / 16.0F, iconSize / 16.0F);
        graphics.item(icon(node), -8, -8);
        graphics.pose().popMatrix();
        if ("locked".equals(state)) {
            int window = (int) Math.round(nodeGui * 0.625 * zoom);
            graphics.fill(cx - window / 2, cy - window / 2, cx - window / 2 + window, cy - window / 2 + window, 0x99140E1C);
        }
        if (selected) {
            int ring = (int) Math.round((nodeGui + 4) * zoom);
            blitKit(graphics, "node_selected", cx - ring / 2, cy - ring / 2, ring, 72);
        }
    }

    private static void blitKit(GuiGraphicsExtractor graphics, String name, int x, int y, int size, int art) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchSheetScene.kit(name), x, y, 0, 0, size, size, art, art, art, art);
    }

    private static void drawHorizontal(GuiGraphicsExtractor graphics, int x1, int x2, int y) {
        graphics.fill(Math.min(x1, x2), y - 1, Math.max(x1, x2) + 1, y + 1, 0xFF756D5E);
    }

    private static void drawVertical(GuiGraphicsExtractor graphics, int x, int y1, int y2) {
        graphics.fill(x - 1, Math.min(y1, y2), x + 1, Math.max(y1, y2) + 1, 0xFF756D5E);
    }

    private void drawNode(GuiGraphicsExtractor graphics, Font font, ProgressionNodeLayoutCatalog.Node node,
                          ProgressionScreenData.KnowledgeRow knowledge,
                          ProgressionScreenData.ResearchRow research, ProgressionScreenData.QuestRow quest,
                          boolean selected, boolean hovered) {
        var frame = ProgressionCanvasGeometry.nodeFrameBounds(screenX(node.x()), screenY(node.y()), camera.zoom());
        int size = frame.width();
        int left = frame.x();
        int top = frame.y();
        boolean achieved = knowledge != null ? knowledge.unlocked() : research != null ? research.level() > 0
                : quest != null && quest.complete();
        boolean purchasable = research != null && research.level() < research.maximumLevel()
                && research.prerequisitesDefined() && research.availability() == ResearchPurchaseRules.Result.PURCHASED;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, achieved ? OBTAINED_BOX : UNOBTAINED_BOX,
                left, top, size, size);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, achieved ? OBTAINED_FRAME : UNOBTAINED_FRAME,
                left, top, size, size);
        if (purchasable) graphics.outline(left, top, size, size, 0xFFE5D7A4);
        if (selected) graphics.outline(left - 2, top - 2, size + 4, size + 4, 0xFFFFFFFF);
        ItemStack icon = icon(node);
        int iconSize = Math.max(8, Math.min(size - 6, (int) Math.round(16 * Math.min(1.0, camera.zoom()))));
        graphics.pose().pushMatrix();
        graphics.pose().translate(screenX(node.x()), screenY(node.y()));
        graphics.pose().scale(iconSize / 16.0F, iconSize / 16.0F);
        graphics.item(icon, -8, -8);
        graphics.pose().popMatrix();
        if (quest != null && quest.complete()) {
            boolean locked = !quest.claimed() && preview == null && ProgressionClientApi.questLock(node.id())
                    != dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.NONE;
            int color = quest.claimed() ? 0xFF55CC88 : locked ? 0xFF8A7A5A : 0xFFFFCC44;
            graphics.outline(left, top, size, size, color);
            graphics.fill(left + size - 6, top, left + size, top + 6, color);
        }
    }

    private ItemStack icon(ProgressionNodeLayoutCatalog.Node node) {
        Item item = resolveIcon(node);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Validates every mapping in the opt-in client harness, including nodes off the current canvas. */
    public static int validateIconMappings() {
        int missing = 0;
        for (var node : ProgressionNodeLayoutCatalog.load().nodes()) {
            Item configured = BuiltInRegistries.ITEM.getValue(Identifier.parse(node.iconItemId()));
            if (configured == null || configured == Items.AIR) {
                missing++;
                resolveIcon(node);
            }
        }
        Item fallback = BuiltInRegistries.ITEM.getValue(Identifier.parse(ProgressionNodeLayoutCatalog.FALLBACK_ICON));
        if (fallback == null || fallback == Items.AIR)
            throw new IllegalStateException("Required progression icon fallback is missing from the runtime item registry");
        return missing;
    }

    private static Item resolveIcon(ProgressionNodeLayoutCatalog.Node node) {
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(node.iconItemId()));
        if (item == null || item == Items.AIR) {
            if (REPORTED_MISSING_ICONS.add(node.id()))
                MoreMinecrafts.LOGGER.warn("Missing progression node icon node={} itemId={}; using {}",
                        node.id(), node.iconItemId(), node.fallbackIconItemId());
            item = BuiltInRegistries.ITEM.getValue(Identifier.parse(node.fallbackIconItemId()));
        }
        return item;
    }

    private List<ClientTooltipComponent> tooltip(Font font, ProgressionNodeLayoutCatalog.Node node,
                                                  ProgressionScreenData.KnowledgeRow knowledge,
                                                  ProgressionScreenData.ResearchRow research, int guiWidth) {
        int maxWidth = Math.max(100, Math.min(300, guiWidth - 56));
        List<ClientTooltipComponent> lines = new ArrayList<>();
        if (knowledge != null) {
            addText(lines, font, Component.translatable(knowledge.titleKey()).withStyle(ChatFormatting.WHITE), maxWidth);
            addText(lines, font, Component.translatable("moreminecrafts.ui.discipline_branch",
                    Component.translatable("moreminecrafts.discipline." + knowledge.discipline()),
                    Component.translatable(node.branchTitleKey())), maxWidth);
            addText(lines, font, Component.translatable("moreminecrafts.ui.knowledge.condition").append(Component.literal(": "))
                    .append(Component.translatable(knowledge.descriptionKey())), maxWidth);
            addText(lines, font, Component.translatable("moreminecrafts.ui.progress",
                    knowledge.conditionProgress(), knowledge.conditionTarget()), maxWidth);
            addText(lines, font, Component.translatable("moreminecrafts.ui.knowledge.reward").append(Component.literal(": "))
                    .append(Component.translatable(rewardKey(knowledge.rewardKey()))), maxWidth);
            addText(lines, font, Component.translatable(knowledge.unlocked()
                    ? "moreminecrafts.ui.state.unlocked" : "moreminecrafts.ui.state.locked"), maxWidth);
            if (knowledge.unresolved()) addText(lines, font,
                    Component.translatable("moreminecrafts.ui.unresolved").withStyle(ChatFormatting.RED), maxWidth);
            return lines;
        }
        if (research != null) {
            addText(lines, font, Component.translatable(research.titleKey()).withStyle(ChatFormatting.WHITE), maxWidth);
            addText(lines, font, Component.translatable("moreminecrafts.ui.discipline_branch",
                    Component.translatable("moreminecrafts.discipline." + research.discipline()),
                    Component.translatable(node.branchTitleKey())), maxWidth);
            // An unclassified tier is a development marker, not player information: show only level progress then.
            boolean tierKnown = "T1".equals(research.tier()) || "T2".equals(research.tier()) || "T3".equals(research.tier());
            addText(lines, font, tierKnown
                    ? Component.translatable("moreminecrafts.ui.research.tier_level",
                            Component.translatable(tierKey(research.tier())), research.level(), research.maximumLevel())
                    : Component.translatable("moreminecrafts.ui.research.level_only",
                            research.level(), research.maximumLevel()), maxWidth);
            String effectLabel = research.maximumLevel() == 1
                    ? (research.level() > 0 ? "moreminecrafts.ui.research.effect.current" : "moreminecrafts.ui.research.effect.next")
                    : "moreminecrafts.ui.research.effect.summary";
            addText(lines, font, Component.translatable(effectLabel), maxWidth);
            addText(lines, font, Component.translatable(research.descriptionKey()), maxWidth);
            if (research.maximumLevel() > 1) addText(lines, font,
                    Component.translatable("moreminecrafts.ui.research.level_effect_unspecified").withStyle(ChatFormatting.GRAY), maxWidth);
            if (!research.prerequisitesDefined()) {
                addText(lines, font, Component.translatable("moreminecrafts.ui.unresolved").withStyle(ChatFormatting.RED), maxWidth);
            } else {
                if (!research.requiredKnowledge().isEmpty()) {
                    String required = research.requiredKnowledge().stream().sorted()
                            .map(ProgressionTreeCanvas::knowledgeName).reduce((a, b) -> a + ", " + b).orElse("");
                    addText(lines, font, Component.translatable(research.catalogVersion().equals("v4")
                            ? "moreminecrafts.ui.research.any_one_requirement" : "moreminecrafts.ui.research.prerequisites", required), maxWidth);
                }
                if (!research.prerequisiteResearch().isEmpty()) {
                    String required = research.prerequisiteResearch().stream().sorted().map(ProgressionTreeCanvas::researchName)
                            .reduce((a, b) -> a + ", " + b).orElse("");
                    addText(lines, font, Component.translatable("moreminecrafts.ui.research.prerequisite_research", required), maxWidth);
                }
            }
            if (research.nextCost() != null) {
                boolean enoughXp = ProgressionClientApi.availableXp() >= research.nextCost().rawXp();
                addText(lines, font, Component.translatable("moreminecrafts.ui.tooltip.cost_xp",
                        research.nextCost().rawXp(), ProgressionClientApi.availableXp())
                        .withStyle(enoughXp ? ChatFormatting.GREEN : ChatFormatting.RED), maxWidth);
                for (var cost : research.nextCost().materials()) {
                    Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(cost.itemId()));
                    if (item == null || item == Items.AIR) continue;
                    int held = ProgressionClientApi.materialCount(cost.itemId());
                    String materialKey = cost.compressedUnits() > 0
                            ? "moreminecrafts.ui.tooltip.material_compressed_row" : "moreminecrafts.ui.tooltip.material_row";
                    Component rowLabel = cost.compressedUnits() > 0
                            ? Component.translatable(materialKey, ProgressionClientApi.materialName(cost.itemId()),
                                    cost.count(), cost.compressedUnits(), held)
                            : Component.translatable(materialKey, ProgressionClientApi.materialName(cost.itemId()), cost.count(), held);
                    String label = rowLabel.getString();
                    lines.add(new ProgressionMaterialTooltipComponent(new ItemStack(item), Component.literal(label)
                            .withStyle(cost.compressedUnits() > 0 ? ChatFormatting.WHITE
                                    : held >= cost.count() ? ChatFormatting.GREEN : ChatFormatting.RED)));
                }
            }
            ChatFormatting stateColor = switch (research.availability()) {
                case PURCHASED -> ChatFormatting.GREEN;
                case ALREADY_PURCHASED, MAX_LEVEL -> ChatFormatting.GRAY;
                default -> ChatFormatting.RED;
            };
            addText(lines, font, Component.translatable("moreminecrafts.ui.purchase.state."
                    + research.availability().name().toLowerCase()).withStyle(stateColor), maxWidth);
            if (ProgressionClientApi.purchasePending(research.id())) {
                addText(lines, font, Component.translatable("moreminecrafts.ui.purchase.pending"), maxWidth);
            } else if (research.availability() == ResearchPurchaseRules.Result.PURCHASED
                    && research.prerequisitesDefined() && research.nextCost() != null) {
                addText(lines, font, Component.translatable("moreminecrafts.ui.purchase.click_to_buy"), maxWidth);
            }
        }
        return lines;
    }

    private record TooltipRow(Component text, boolean scrollable) {}

    private Component entityName(ProgressionScreenData.QuestTarget target) {
        if (net.minecraft.locale.Language.getInstance().has(target.titleKey())) return Component.translatable(target.titleKey());
        if (reportedMissingNames.add(target.entityId()))
            dev.itzgamesgd.moreminecrafts.MoreMinecrafts.LOGGER.warn("Missing quest entity name key {} for {}",
                    target.titleKey(), target.entityId());
        return Component.translatable("moreminecrafts.ui.quest.unknown_entity");
    }

    /** True when every target of the quest has a finished localized name (used by validation). */
    public boolean questNamesResolved(ProgressionScreenData.QuestRow quest) {
        for (var group : quest.groups()) for (var target : group.targets())
            if (!net.minecraft.locale.Language.getInstance().has(target.titleKey())) return false;
        return true;
    }

    private List<TooltipRow> questTooltipRows(ProgressionScreenData.QuestRow quest) {
        List<TooltipRow> rows = new ArrayList<>();
        rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.tooltip.title",
                questTitle(quest), quest.progress(), quest.target()).withStyle(ChatFormatting.WHITE), false));
        rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.reward", quest.rewardRawXp())
                .withStyle(ChatFormatting.GOLD), false));
        var rewardSpec = dev.itzgamesgd.moreminecrafts.progression.XpQuestCatalogData.catalog().quests().stream()
                .filter(spec -> spec.id().equals(quest.id())).findFirst().orElse(null);
        if (rewardSpec != null && !rewardSpec.itemRewards().isEmpty()) {
            var names = new StringBuilder();
            for (var reward : rewardSpec.itemRewards()) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getOptional(net.minecraft.resources.Identifier.parse(reward.item()));
                if (item.isEmpty()) continue;
                if (!names.isEmpty()) names.append(", ");
                names.append(reward.count()).append("x ").append(new ItemStack(item.get()).getHoverName().getString());
            }
            if (!names.isEmpty()) rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.reward_items",
                    names.toString()).withStyle(ChatFormatting.GOLD), false));
        }
        if (preview == null) {
            var lock = quest.claimed() ? dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.NONE
                    : ProgressionClientApi.questLock(quest.id());
            String state = quest.claimed() ? "claimed" : ProgressionClientApi.claimPending(quest.id()) ? "pending"
                    : lock == dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.PARENT ? "locked_parent"
                    : lock == dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.CHAPTER ? "locked_chapter"
                    : quest.complete() ? "claim" : "incomplete";
            rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest." + state)
                    .withStyle(quest.claimed() ? ChatFormatting.GREEN : ChatFormatting.YELLOW), false));
            rows.add(new TooltipRow(Component.translatable(quest.objectiveKey()).withStyle(ChatFormatting.GRAY), true));
        }
        if (preview != null) {
            String sub = preview.subOf(quest.id());
            rows.add(new TooltipRow(Component.literal(preview.detail(quest.id())).withStyle(ChatFormatting.AQUA), false));
            if (sub != null) rows.add(new TooltipRow(preview.subTitle(sub).copy().withStyle(ChatFormatting.DARK_AQUA), false));
        }
        int total = quest.groups().stream().mapToInt(group -> group.targets().size()).sum();
        boolean choose = quest.groups().size() == 1 && quest.target() < total;
        if (choose) rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.tooltip.choose",
                quest.target(), total).withStyle(ChatFormatting.GRAY), false));
        boolean grouped = quest.groups().size() > 1;
        for (ProgressionScreenData.QuestGroup group : quest.groups()) {
            if (grouped) rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.group." + group.id())
                    .append(Component.literal(group.complete() ? " ✓" : " ○"))
                    .withStyle(group.complete() ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true));
            else if (choose) rows.add(new TooltipRow(Component.translatable("moreminecrafts.ui.quest.group.candidates",
                    group.targets().size()).withStyle(ChatFormatting.YELLOW), true));
            List<ProgressionScreenData.QuestTarget> targets = new ArrayList<>(group.targets());
            if (choose) targets.sort(java.util.Comparator.comparing(target -> entityName(target).getString()));
            for (ProgressionScreenData.QuestTarget target : targets) {
                rows.add(new TooltipRow(Component.literal(target.complete() ? (grouped ? "  ✓ " : "✓ ") : (grouped ? "  ○ " : "○ "))
                        .append(entityName(target)).withStyle(target.complete() ? ChatFormatting.GREEN : ChatFormatting.GRAY), true));
            }
        }
        return rows;
    }

    private static final int TIP_PAD = 6, TIP_LINE = 10, TIP_SEPARATOR = 4, TIP_MARGIN = 6, TIP_SCROLLBAR = 5;

    /** Text and size of the quest tooltip, independent of where it is placed. */
    private record TooltipSizing(int width, int fixedHeight, int listHeight, int separatorHeight, int fullHeight,
                                 List<net.minecraft.util.FormattedCharSequence> fixed,
                                 List<net.minecraft.util.FormattedCharSequence> list) {}

    private TooltipSizing questTooltipSizing(Font font, ProgressionScreenData.QuestRow quest) {
        List<TooltipRow> rows = questTooltipRows(quest);
        // Responsive limit: at most 250 px, but never more than ~42% of the canvas, so a small GUI (scale 3) keeps room
        // for the nodes the tooltip would otherwise hide. Long content scrolls inside the tooltip instead.
        int responsiveCap = largeGraph() ? (int) (viewport.width() * 0.42) : 250; // production tooltips keep their size
        int maxWidth = Math.max(120, Math.min(Math.min(250, responsiveCap), viewport.width() - TIP_MARGIN * 2));
        int natural = 0;
        for (TooltipRow row : rows) natural = Math.max(natural, font.width(row.text()));
        int width = Math.max(110, Math.min(maxWidth, natural + TIP_PAD * 2 + TIP_SCROLLBAR));
        int textWidth = width - TIP_PAD * 2 - TIP_SCROLLBAR;
        List<net.minecraft.util.FormattedCharSequence> fixed = new ArrayList<>(), list = new ArrayList<>();
        for (TooltipRow row : rows) (row.scrollable() ? list : fixed).addAll(font.split(row.text(), textWidth));
        int fixedHeight = fixed.size() * TIP_LINE;
        int listHeight = list.size() * TIP_LINE;
        int separatorHeight = list.isEmpty() ? 0 : TIP_SEPARATOR;
        int fullHeight = TIP_PAD * 2 + fixedHeight + separatorHeight + listHeight;
        return new TooltipSizing(width, fixedHeight, listHeight, separatorHeight, fullHeight, fixed, list);
    }

    /**
     * Where the tooltip goes: {x, y, height, nodesCovered, captionsCovered, anchorCovered}. Large graphs use the
     * collision-aware choice; the production three-node layout keeps its original rule and never covers a node.
     */
    private int[] questTooltipPlacement(Font font, ProgressionNodeLayoutCatalog.Node node, TooltipSizing sizing, int guiHeight) {
        int maxHeight = Math.max(60, Math.min(viewport.height() - TIP_MARGIN * 2, Math.min(190, (int) (guiHeight * 0.7))));
        var frame = nodeFrame(node);
        List<ProgressionCanvasGeometry.Rect> allFrames = new ArrayList<>();
        for (var other : nodes) allFrames.add(ProgressionCanvasGeometry.nodeFrameBounds(
                screenX(other.x()), screenY(other.y()), camera.zoom()));
        int[] placement = null;
        // Prefer three visible list rows, then two, then one, before ever overlapping a node.
        for (int wantedRows = 3; wantedRows >= 1 && placement == null; wantedRows--) {
            int minUseful = Math.min(sizing.fullHeight(), TIP_PAD * 2 + sizing.fixedHeight() + sizing.separatorHeight() + TIP_LINE * wantedRows);
            int wanted = Math.min(sizing.fullHeight(), maxHeight);
            if (largeGraph()) {
                var selected = selectedId != null && !selectedId.equals(node.id()) && byId.containsKey(selectedId)
                        ? nodeFrame(byId.get(selectedId)) : null;
                int[] c = QuestTooltipPlacement.choose(frame, selected, allFrames, captionFrames(font), sizing.width(), wanted,
                        minUseful, viewport, TIP_MARGIN);
                // Accept once the tooltip covers no node other than its own anchor; otherwise try fewer rows.
                if (wantedRows == 1 || c[3] - c[5] == 0) placement = c;
            } else {
                int[] c = QuestTooltipPlacement.place(frame, allFrames, sizing.width(), wanted, minUseful, viewport, TIP_MARGIN);
                if (wantedRows == 1 || c[3] == 1) placement = new int[] {c[0], c[1], c[2], 0, 0, 0};
            }
        }
        return placement;
    }

    /** Screen rectangles of the sub-branch captions drawn at this level, so the tooltip can avoid them. */
    private List<ProgressionCanvasGeometry.Rect> captionFrames(Font font) {
        List<ProgressionCanvasGeometry.Rect> out = new ArrayList<>();
        if (!largeGraph() || level == QuestLevelOfDetail.Level.CHAPTER_INDEX) return out;
        for (var sub : questLayout.subBranches()) {
            int width = font.width(subTitleFor(sub));
            int sy = screenY(sub.y()) + 3;
            if (sy + font.lineHeight < viewport.y() || sy > viewport.bottom() || screenX(sub.right()) < viewport.x()) continue;
            out.add(new ProgressionCanvasGeometry.Rect(captionX(sub, width), sy, width, font.lineHeight));
        }
        return out;
    }

    private void drawQuestTooltip(GuiGraphicsExtractor graphics, Font font,
                                  ProgressionNodeLayoutCatalog.Node node, ProgressionScreenData.QuestRow quest) {
        if (quest == null) return;
        if (!quest.id().equals(tooltipQuestId)) { tooltipQuestId = quest.id(); tooltipScroll = 0; }
        var sizing = questTooltipSizing(font, quest);
        int[] placement = questTooltipPlacement(font, node, sizing, graphics.guiHeight());
        int width = sizing.width();
        int visibleHeight = Math.max(TIP_LINE, (placement[2] - TIP_PAD * 2 - sizing.fixedHeight() - sizing.separatorHeight()) / TIP_LINE * TIP_LINE);
        boolean scrolls = !sizing.list().isEmpty() && sizing.listHeight() > visibleHeight;
        if (!scrolls) visibleHeight = sizing.listHeight();
        int height = TIP_PAD * 2 + sizing.fixedHeight() + sizing.separatorHeight() + visibleHeight;
        var frame = nodeFrame(node);
        tooltipWidth = width;
        tooltipHeight = height;
        tooltipX = placement[0];
        tooltipY = placement[1] + placement[2] <= frame.y() ? placement[1] + placement[2] - height : placement[1];
        graphics.fill(tooltipX, tooltipY, tooltipX + width, tooltipY + height, 0xFF100D0A);
        graphics.outline(tooltipX, tooltipY, width, height, 0xFFC8A951);
        graphics.outline(tooltipX + 1, tooltipY + 1, width - 2, height - 2, 0x55000000);

        int y = tooltipY + TIP_PAD;
        for (var line : sizing.fixed()) { graphics.text(font, line, tooltipX + TIP_PAD, y, 0xFFE8E5DE, false); y += TIP_LINE; }
        int listTop = y + sizing.separatorHeight();
        int visibleLines = Math.max(1, visibleHeight / TIP_LINE);
        int maxScroll = Math.max(0, sizing.list().size() - visibleLines);
        tooltipScroll = Math.min(tooltipScroll, maxScroll);
        if (sizing.separatorHeight() > 0) graphics.fill(tooltipX + TIP_PAD, y + 1, tooltipX + width - TIP_PAD, y + 2, 0xFF49443A);
        graphics.enableScissor(tooltipX + 1, listTop, tooltipX + width - 1, listTop + visibleHeight);
        try {
            int rowY = listTop - tooltipScroll * TIP_LINE;
            for (var line : sizing.list()) { graphics.text(font, line, tooltipX + TIP_PAD, rowY, 0xFFE0DED8, false); rowY += TIP_LINE; }
        } finally { graphics.disableScissor(); }
        if (scrolls) {
            int trackX = tooltipX + width - TIP_SCROLLBAR;
            graphics.fill(trackX, listTop, trackX + 2, listTop + visibleHeight, 0xFF49443A);
            int thumbHeight = Math.max(12, visibleHeight * visibleLines / Math.max(1, sizing.list().size()));
            int travel = Math.max(0, visibleHeight - thumbHeight);
            int thumbY = listTop + (int) Math.round(travel * tooltipScroll / (double) Math.max(1, maxScroll));
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, 0xFFE0D9C7);
        }
    }

    private static void addText(List<ClientTooltipComponent> target, Font font, Component value, int maxWidth) {
        font.split(value, maxWidth).forEach(line -> target.add(ClientTooltipComponent.create(line)));
    }

    private static int clampTooltipOrigin(int preferred, int screenExtent, int tooltipExtent) {
        int margin = 12;
        int maximum = Math.max(margin, screenExtent - tooltipExtent - margin);
        return Math.max(margin, Math.min(preferred, maximum));
    }

    private static String knowledgeName(int number) {
        return KnowledgeCatalog.entries().stream().filter(entry -> entry.number() == number)
                .findFirst().map(entry -> Component.translatable(entry.titleKey()).getString())
                .orElse(Component.translatable("moreminecrafts.ui.unresolved").getString());
    }

    private static String researchName(String id) {
        var definition = ResearchCatalog.byId(id);
        return definition == null ? Component.translatable("moreminecrafts.ui.unresolved").getString()
                : Component.translatable(definition.titleKey()).getString();
    }

    private static String rewardKey(String key) {
        return switch (key) {
            case "rare_mob_damage" -> "moreminecrafts.ui.reward.unresolved";
            case "parachute_recipe" -> "moreminecrafts.ui.reward.recipe";
            case "sapling_drop" -> "moreminecrafts.ui.reward.sapling";
            default -> key.endsWith("_damage") ? "moreminecrafts.ui.reward.damage"
                    : key.endsWith("_xp") ? "moreminecrafts.ui.reward.xp"
                    : key.endsWith("_guide") || key.endsWith("_info") || key.endsWith("_hint") ? "moreminecrafts.ui.reward.guide"
                    : key.endsWith("_durability") ? "moreminecrafts.ui.reward.durability"
                    : "moreminecrafts.ui.reward.unlock";
        };
    }

    private static String tierKey(String tier) {
        return switch (tier) {
            case "T1" -> "moreminecrafts.ui.tier.t1";
            case "T2" -> "moreminecrafts.ui.tier.t2";
            case "T3" -> "moreminecrafts.ui.tier.t3";
            default -> "moreminecrafts.ui.tier.unresolved";
        };
    }

    private int screenX(double worldX) {
        return (int) Math.round(ProgressionCanvasGeometry.worldToScreenX(camera, viewport.x(), worldX));
    }
    private int screenY(double worldY) {
        return (int) Math.round(ProgressionCanvasGeometry.worldToScreenY(camera, viewport.y(), worldY));
    }

}
