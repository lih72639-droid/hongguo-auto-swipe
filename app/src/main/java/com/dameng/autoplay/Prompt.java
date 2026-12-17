package com.dameng.autoplay;

import java.util.Base64;

final class Prompt {
    // 来自用户截图的八字二值模板，144 × 16。
    static final byte[] mask=Base64.getDecoder().decode("AwAAAAABgCDAAAAAAIAACAjAAwAZ/wExgGDgAP8H/8H+GBjAAwAPgwM9sEf8fv8H4AHu2D/+AwAF+wJ1oMDABpMH/4GC2HDAAwABmwb34J/8ZpsH/8H+2P/+A/4x/4/xgff8NpsAwAH+2LDAA/4f/8e/8fNkNJsP/+GY2D/+AwAL/8E38GHsHJMBgAH/2DDAAwAD/8MzgMZgHJMD/4H+2D/+AwAMgwf34PNgDJsHAIEY2DGAAwAM/wf1sf/8HLsP/4H+2H/+AwAcgwA9sA/+HjgdAIHC2H/+AwAY/wBxgDDgM3iB/4PCGAewAwAY/w/xgfn4csiB/4PCGB28//8Yhw8/+YccY4+B/4L+eHGPAAAQhwAf8A4EAwcB/4J+cEGA");
    // 竖屏底部的“上滑继续观看短剧”，不包含左侧的动态箭头。
    static final byte[] portraitMask=Base64.getDecoder().decode("AQAAAACAACBAAAAAAEDAAAABAYAY/4GwgCBgAP8H/8CD/B/BAYAMgYM0kGf8P8EAMAD4ACBJAYAE+YI2sEhAAsED/8H4ACBJAYAAiYZy4J/8IskD/8Ej+D/JAf4x/8fwgff+MtkAYAMj/DAJAYAf/8G38LMkHtkP//AiDCMJAYADAMGzgCGkDNkAwAP+DD/pAYAD/8MygEYgDNkB/8H7/DMJAYAIgYM24NEgDNkDgMBj+CMJAYAM/we0sPAgDtkH/8BjCC/JAYAIgYA8kAf+GjgNgMBxGChJAYAY/wAwgAhgEyjB/8DZkGhBAYAYgYPwAPj4MGjB/8CIMGhB//8QgQc/8IOMYc+BgMGH/E/DAAAQhwAf8AwCAwcA/8EH/E/G");
    static boolean countdown(String s){return s.contains("秒后可继续上滑观看短剧") || s.contains("秒后可继续上划观看短剧");}
    static boolean text(String s){return s.matches(".*上[滑划]继续观看([剧续]集|短剧).*");}
    static boolean white(int p,int level){return (p&255)>level && ((p>>8)&255)>level && ((p>>16)&255)>level;}
    static int score(int[] p,int w,int h,boolean portrait){
        // 右侧广告标识和中间视频不应改变提示文字的边界。
        int best=0;
        for(int level:new int[]{165,210,105}){
            int[][] bands=portrait?new int[][]{{0,45},{33,73},{15,85},{0,100}}:new int[][]{{32,65},{23,60},{37,74},{25,100},{0,100}};
            for(int[] band:bands){
                best=Math.max(best,scan(p,w,h,w*band[0]/100,w*band[1]/100,level,portrait?portraitMask:mask));
                if(best>=76)return best;
            }
        }
        return best;
    }
    static int scan(int[] p,int w,int h,int start,int end,int level,byte[] template){
        int best=0;
        // 按空行分出文字带，再以左右空隙定位整句。
        for(int row=0;row<h;row++){
            int count=0;
            for(int x=start;x<end && count<5;x++) if(white(p[row*w+x],level))count++;
            if(count<5)continue;
            int top=row;
            while(row<h){
                count=0;
                for(int x=start;x<end && count<5;x++)if(white(p[row*w+x],level))count++;
                if(count<5)break;
                row++;
            }
            int height=row-top;
            if(height<12 || height>w/6)continue;
            int left=-1,right=-1;
            for(int x=start;x<=end;x++){
                boolean ink=false;
                if(x<end)for(int y=top;y<row;y++)if(white(p[y*w+x],level)){ink=true;break;}
                if(ink){if(left<0)left=x;right=x;}
                if(left>=0 && (x==end || x-right>height*.35)){
                    int width=right-left+1;
                    if(width>height*7.6 && width<height*10){
                        int same=0;
                        for(int i=0;i<2304;i++){
                            int xx=left+((i%144)*2+1)*width/288;
                            int yy=top+((i/144)*2+1)*height/32;
                            if(white(p[yy*w+xx],level)==((template[i/8]&(128>>(i%8)))!=0))same++;
                        }
                        best=Math.max(best,same*100/2304);
                    }
                    left=-1;
                }
            }
        }
        return best;
    }
}
