package com.mark.capmonitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Lightweight dark-green engineering waveform / oscilloscope view.
 * Zero external charting libraries — works cleanly on API 21+.
 */
public class GraphView extends View {

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private ArrayList<Float> data = new ArrayList<>();
    private String unit = "";
    private int lineColor = Color.rgb(52, 211, 153);
    private int fillColor = Color.argb(42, 52, 211, 153);
    private float fixedMin = Float.NaN;
    private float fixedMax = Float.NaN;

    public GraphView(Context context) {
        super(context);
        setBackgroundColor(Color.rgb(9, 24, 18));

        gridPaint.setColor(Color.rgb(28, 62, 48));
        gridPaint.setStrokeWidth(1.5f);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(4f);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(Color.rgb(203, 230, 217));
        textPaint.setTextSize(26f);
    }

    public void setUnit(String unit) {
        this.unit = unit != null ? unit : "";
    }

    public void setLineColor(int rgb) {
        this.lineColor = rgb;
        this.fillColor = Color.argb(42, Color.red(rgb), Color.green(rgb), Color.blue(rgb));
    }

    public void setFixedRange(float min, float max) {
        this.fixedMin = min;
        this.fixedMax = max;
    }

    public void setData(ArrayList<Float> series) {
        this.data = series != null ? series : new ArrayList<Float>();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padTop = 34f;
        float padBottom = 16f;
        float padSide = 14f;
        float plotH = Math.max(10f, h - padTop - padBottom);
        float plotW = Math.max(10f, w - padSide * 2f);

        for (int i = 0; i <= 4; i++) {
            float y = padTop + plotH * i / 4f;
            canvas.drawLine(padSide, y, w - padSide, y, gridPaint);
        }

        if (data.size() < 2) {
            textPaint.setColor(Color.rgb(159, 184, 172));
            canvas.drawText("Waiting for live readings...", padSide + 8f, h / 2f, textPaint);
            return;
        }

        float min = Float.isNaN(fixedMin) ? data.get(0) : fixedMin;
        float max = Float.isNaN(fixedMax) ? data.get(0) : fixedMax;
        if (Float.isNaN(fixedMin) || Float.isNaN(fixedMax)) {
            for (float v : data) {
                if (Float.isNaN(fixedMin) && v < min) min = v;
                if (Float.isNaN(fixedMax) && v > max) max = v;
            }
        }
        float span = max - min;
        if (span < 1e-4f) {
            max = min + 1f;
            span = 1f;
        }

        linePath.reset();
        fillPath.reset();
        int n = data.size();
        for (int i = 0; i < n; i++) {
            float x = padSide + plotW * i / Math.max(1, n - 1);
            float norm = (data.get(i) - min) / span;
            norm = Math.max(0f, Math.min(1f, norm));
            float y = padTop + plotH * (1f - norm);
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, padTop + plotH);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
        }
        fillPath.lineTo(padSide + plotW, padTop + plotH);
        fillPath.close();

        fillPaint.setColor(fillColor);
        canvas.drawPath(fillPath, fillPaint);

        linePaint.setColor(lineColor);
        canvas.drawPath(linePath, linePaint);

        float latest = data.get(n - 1);
        textPaint.setColor(Color.rgb(236, 253, 245));
        String label = String.format(Locale.US, "latest: %.3f %s   min: %.2f   max: %.2f",
                latest, unit, min, max);
        canvas.drawText(label, padSide + 4f, 24f, textPaint);
    }
}
