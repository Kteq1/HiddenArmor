package me.kteq.hiddenarmor.handler;

public interface PacketHandler {
    void init();
    void close();
    ArmorUpdateHandler getArmorUpdater();
}