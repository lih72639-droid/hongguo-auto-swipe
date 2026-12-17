package com.dameng.autoplay;

final class SwipeGate {
    private long next;
    private int hits,misses,attempts;

    // 连续命中再滑动。持续显示时仅补划一次，连续消失后再解锁。
    int check(boolean visible,long now){
        if(!visible){
            hits=0;
            if(++misses>=4)attempts=0;
            return 0;
        }
        misses=0;
        if(++hits<2 || now<next || attempts>=2)return 0;
        hits=0;
        next=now+1000;
        return ++attempts;
    }
    // 仅首次上划后的两轮复查提速，给系统截图限频留出余量。
    int delay(long now){return attempts==1 && now<next ? 530 : 700;}
    void interrupt(){hits=misses=0;}
}
