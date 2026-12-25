package dev.shootermode.client;

/** Pure geometry for already displayed ordinary match status and compact point cards. */
final class MatchBottomHud {
    static final int CARD_HEIGHT=20, GAP=4, STATUS_HEIGHT=12, OVERFLOW_HEIGHT=10;
    private MatchBottomHud() {}

    record Layout(int width,int top,int statusY,int pointsY,int overflowY,int cardWidth,int columns,int count) {
        int rowCount(int row) { return Math.min(columns,count-row*columns); }
        int cardX(int index) {
            int row=index/columns, column=index%columns, n=rowCount(row);
            return (width-(n*cardWidth+(n-1)*GAP))/2+column*(cardWidth+GAP);
        }
        int cardY(int index) { return pointsY+index/columns*(CARD_HEIGHT+GAP); }
    }

    static Layout plan(int width,int height,int statusWidth,int points,int columns,int overflowWidth,
                       FieldDisplay.Layout existing,boolean occupiedLeft,boolean effects) {
        int n=Math.max(0,points),cols=Math.max(1,columns),used=Math.min(cols,n);
        int card=used==0?44:Math.min(44,(width-16-(used-1)*GAP)/used);
        if(card<36) return null;
        int rows=n==0?0:(n+cols-1)/cols;
        int gridH=rows==0?0:rows*CARD_HEIGHT+(rows-1)*GAP;
        int statusH=statusWidth>0?STATUS_HEIGHT:0;
        int overflowH=overflowWidth>0?OVERFLOW_HEIGHT:0;
        int parts=(statusH>0?1:0)+(gridH>0?1:0)+(overflowH>0?1:0);
        if(parts==0) return null;
        int groupH=statusH+gridH+overflowH+(parts-1)*GAP;
        int groupW=Math.max(statusWidth,Math.max(overflowWidth,used*card+Math.max(0,used-1)*GAP));
        if(groupW>width-16) return null;
        int x=(width-groupW)/2;
        // Existing notices remain untouched; reserve their normal upper-left footprint.
        FieldDisplay.Box notices=new FieldDisplay.Box(8,occupiedLeft?98:53,occupiedLeft?188:279,80);
        FieldDisplay.Box sideEffects=effects?new FieldDisplay.Box(width-120,0,120,Math.max(0,height-66)):new FieldDisplay.Box(0,0,0,0);
        for(int y=height-8-groupH;y>=height/2+14;y--) {
            FieldDisplay.Box padded=new FieldDisplay.Box(x-3,y-3,groupW+6,groupH+6);
            if(padded.overlaps(existing.status())||padded.overlaps(existing.devices())||padded.overlaps(existing.nativePanel())
                ||padded.overlaps(notices)||padded.overlaps(sideEffects)) continue;
            int cursor=y,status=-1,grid=-1,overflow=-1;
            if(statusH>0) { status=cursor; cursor+=statusH+GAP; }
            if(gridH>0) { grid=cursor; cursor+=gridH+GAP; }
            if(overflowH>0) overflow=cursor;
            return new Layout(width,y,status,grid,overflow,card,cols,n);
        }
        return null;
    }
}
