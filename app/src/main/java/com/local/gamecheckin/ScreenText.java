package com.local.gamecheckin;
import android.graphics.Rect;
/** Screenshot evidence, deliberately separate from accessibility nodes. */
final class ScreenText {
    final String text;final double confidence;final Rect bounds;
    ScreenText(String value,double score,Rect box){text=Frame.norm(value);confidence=score;bounds=box;}
}
