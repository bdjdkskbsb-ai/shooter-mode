package dev.shootermode.client;

/** Geometry only. Every control retains its vanilla widget and handler. */
final class AdminPanelLayout {
    static final int PAD=10, GAP=6, LINE=24;
    private AdminPanelLayout() { }

    static Header header(int w,int h,int tabs) {
        boolean side=w>=360 && h>=210;
        int bottom=Math.max(1,h-18);
        if(side){
            int navW=Math.max(70,Math.min(126,(int)Math.round(w*.145)));
            int navY=44, step=Math.max(16,Math.min(29,(bottom-navY-13)/tabs));
            int contentX=PAD+navW+10;
            return new Header(true,1,tabs,67,bottom,PAD,navY,navW,step,contentX,
                Math.max(1,w-contentX-PAD-5),44);
        }
        int navW=Math.max(1,w-2*PAD);
        int cols=Math.max(1,Math.min(tabs,(navW+4)/58));
        int lines=(tabs+cols-1)/cols;
        int titleY=35+lines*19+3;
        return new Header(false,cols,lines,titleY+23,bottom,PAD,32,navW,19,PAD,
            Math.max(1,w-2*PAD-5),titleY);
    }

    static int columnsWidth(int width,int columns) {
        return Math.max(1,(width-(columns-1)*4)/columns);
    }

    static Controls controls(int width,boolean label,boolean heading,int... requested) {
        if(requested.length==0)return new Controls(width,6,heading?22:21,new int[0],new int[0],new int[0]);
        int[] xs=new int[requested.length],ys=new int[requested.length],widths=new int[requested.length];
        int total=0;
        for(int i=0;i<widths.length;i++){
            widths[i]=Math.max(1,Math.min(width,requested[i]));
            total+=widths[i]+(i==0?0:4);
        }
        boolean inline=label&&!heading&&width-total-4>=92;
        int labelWidth=inline?width-total-4:width;
        int x=inline?width-total:0, y=label&&!inline?14:0;
        for(int i=0;i<widths.length;i++){
            if(x>0 && x+widths[i]>width){x=0;y+=22;}
            xs[i]=x;ys[i]=y+3;x+=widths[i]+4;
        }
        return new Controls(labelWidth,inline?7:4,y+24,xs,ys,widths);
    }

    /** Centered groups of equal-width ordinary action buttons; each wrapped line is balanced. */
    static Controls centeredButtons(int width,boolean label,int count,int preferred,int minimum) {
        width=Math.max(1,width);
        if(count==0)return controls(width,label,false);
        int columns=Math.min(count,Math.max(1,(width+4)/(minimum+4)));
        int size=Math.min(preferred,Math.max(1,(width-(columns-1)*4)/columns));
        int[] xs=new int[count],ys=new int[count],widths=new int[count];
        int y=label?14:0;
        for(int i=0;i<count;){
            int cells=Math.min(columns,count-i);
            int x=(width-cells*size-(cells-1)*4)/2;
            for(int j=0;j<cells;j++,i++){
                xs[i]=x+j*(size+4);
                ys[i]=y+3;
                widths[i]=size;
            }
            if(i<count)y+=22;
        }
        return new Controls(width,4,y+24,xs,ys,widths);
    }

    /** Shared dashboard card action width. Prefer two columns only when labels have room. */
    static int cardActionWidth(int inside,int minimum,int preferred) {
        inside=Math.max(1,inside);
        int available=inside>=2*minimum+4?(inside-4)/2:inside;
        return Math.max(1,Math.min(preferred,available));
    }

    /** Equal action widths and centered groups in the card body; footer alignment is by row. */
    static Controls cardActions(int inside,int start,int count,int size) {
        inside=Math.max(1,inside);
        size=Math.max(1,Math.min(size,inside));
        int columns=Math.min(count,Math.max(1,(inside+4)/(size+4)));
        int[] xs=new int[count],ys=new int[count],widths=new int[count];
        int y=start;
        for(int i=0;i<count;){
            int cells=Math.min(columns,count-i);
            int x=(inside-cells*size-(cells-1)*4)/2;
            for(int j=0;j<cells;j++,i++){
                xs[i]=x+j*(size+4);
                ys[i]=y+3;
                widths[i]=size;
            }
            if(i<count)y+=22;
        }
        return new Controls(inside,0,y+24,xs,ys,widths);
    }

    static boolean wideMap(Header frame) {
        return frame.contentW()>=300 && frame.bottom()-frame.top()>=115;
    }

    static int mapWidth(Header frame) {
        int work=frame.contentW();
        if(!wideMap(frame))return work;
        // Keep 70–75% on standard/wide screens; retain a usable compact inspector.
        return Math.max(1,Math.min((int)Math.round((work-GAP)*.735),work-GAP-84));
    }

    static int cardColumns(int contentWidth) {
        return contentWidth>=270?3:contentWidth>=180?2:1;
    }

    record Controls(int labelWidth,int labelY,int height,int[] xs,int[] ys,int[] widths) { }
    record Header(boolean side,int columns,int lines,int top,int bottom,int navX,int navY,int navW,int navStep,
                  int contentX,int contentW,int titleY) { }
}
