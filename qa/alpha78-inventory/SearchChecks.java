package dev.shootermode.survival.pack;

import java.util.Random;

/** Verify recovery projection against an independent per-cell occupancy table. */
public final class SearchChecks {
    public static void main(String[] args){
        Random rng=new Random(155);
        int checked=0;
        for(int run=0;run<500;run++){
            SearchSheets sheets=new SearchSheets();
            int[][] sizes={{1,1},{1,2},{2,2},{2,1},{3,1},{4,2},{5,2}};
            int[][] expected=new int[27][];
            for(int row=0;row<27;row++){
                int[] size=expected[row]=sizes[run<sizes.length?run:rng.nextInt(sizes.length)];
                sheets.add(row,size[0],size[1],rng.nextBoolean());
            }
            int next=0;
            for(int page=0;page<sheets.count();page++){
                boolean[] occupied=new boolean[27];
                for(var tile:sheets.page(page)){
                    int[] size=expected[next++];
                    if(tile.source()!=next-1 || tile.width()!=size[tile.turned()?1:0]
                            || tile.height()!=size[tile.turned()?0:1]
                            || tile.anchor()%9+tile.width()>9 || tile.anchor()/9+tile.height()>3)
                        throw new AssertionError(tile);
                    for(int y=0;y<tile.height();y++)for(int x=0;x<tile.width();x++){
                        int cell=tile.anchor()+9*y+x;
                        if(occupied[cell])throw new AssertionError("overlap "+tile);
                        occupied[cell]=true;
                    }
                    checked++;
                }
            }
            if(next!=27)throw new AssertionError("missing row");
        }
        System.out.println("SearchChecks: "+checked+" source rows passed");
    }
}
