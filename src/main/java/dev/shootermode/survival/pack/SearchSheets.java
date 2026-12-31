package dev.shootermode.survival.pack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Read-only projection of a recovery page. Never renumber its source rows. */
public final class SearchSheets {
    public record Tile(int source,int anchor,int width,int height,boolean turned) {}
    private final List<PackGridRules.Entry> occupied=new ArrayList<>();
    private final List<List<Tile>> pages=new ArrayList<>();
    public SearchSheets(){pages.add(new ArrayList<>());}
    public int count(){return pages.size();}
    public List<Tile> page(int page){return List.copyOf(pages.get(page));}
    public void add(int row,int width,int height,boolean turn){
        var size=new PackGridRules.Size(width,height);
        var id=new UUID(0,row+1L);
        if((turn?width:height)>3)turn=!turn;
        var slot=PackGridRules.find(3,occupied,id,size,turn);
        if(slot.isEmpty()){
            occupied.clear();
            pages.add(new ArrayList<>());
            slot=PackGridRules.find(3,occupied,id,size,turn);
        }
        var entry=slot.orElseThrow();
        occupied.add(entry);
        var shape=entry.footprint();
        pages.get(count()-1).add(new Tile(row,entry.row()*9+entry.column(),shape.width(),shape.height(),turn));
    }
}
