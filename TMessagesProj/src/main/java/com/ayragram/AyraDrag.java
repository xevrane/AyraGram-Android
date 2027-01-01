package com.ayragram;

import android.view.View;
import org.telegram.ui.Components.RecyclerListView;
import java.util.HashSet;

public final class AyraDrag implements RecyclerListView.onMultiSelectionChanged {
    public interface Row {
        long id(View view);
        void toggle(View view);
    }
    private final RecyclerListView list;
    private final Row row;
    private final HashSet<Long> added = new HashSet<>();

    private AyraDrag(RecyclerListView list, Row row) {
        this.list = list;
        this.row = row;
    }
    public static void start(RecyclerListView list, int position, Row row) {
        if (position >= 0 && AyraConfig.dragSelection.get()) {
            list.startMultiselect(position, false, new AyraDrag(list, row));
        }
    }
    @Override public void onSelectionChanged(int position, boolean selected, float x, float y) {
        if (list.getLayoutManager() == null) return;
        View view = list.getLayoutManager().findViewByPosition(position);
        if (view == null) return;
        long id = row.id(view);
        if (id != 0 && (selected ? added.add(id) : added.remove(id))) row.toggle(view);
    }
    @Override public boolean canSelect(int position) { return position >= 0; }
    @Override public int checkPosition(int position, boolean fromTop) { return position; }
    @Override public boolean limitReached() { return false; }
    @Override public void getPaddings(int[] bounds) {
        bounds[0] = list.getPaddingTop();
        bounds[1] = list.getPaddingBottom();
    }
    @Override public void scrollBy(int dy) { list.scrollBy(0, dy); }
}
