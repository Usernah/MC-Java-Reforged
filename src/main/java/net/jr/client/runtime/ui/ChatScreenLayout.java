package net.jr.client.runtime.ui;

public interface ChatScreenLayout {
    int chatHistoryBottomMargin(int fallback);
    int chatHistoryHeight(int fallback, double chatScale);
}
