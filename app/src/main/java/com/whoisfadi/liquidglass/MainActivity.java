package com.whoisfadi.liquidglass;

import android.Manifest;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class MainActivity extends AppCompatActivity implements IconAdapter.Listener {

    private static final String[] PRESET_NAMES = {"Clear", "Frosted", "Tinted", "Aurora"};
    private static final String[] SHAPE_NAMES = {"Squircle", "Circle", "Rounded"};
    private static final String PREFS = "liquid_glass";
    private static final int REQUEST_STORAGE = 11;

    private final Handler main = new Handler(Looper.getMainLooper());

    private IconAdapter adapter;
    private LinearLayout presetRow;
    private LinearLayout shapeRow;
    private TextView subtitle;
    private EditText search;

    private int preset = IconRenderer.PRESET_CLEAR;
    private int shape = IconRenderer.SHAPE_SQUIRCLE;
    private Runnable pendingAction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        preset = prefs.getInt("preset", IconRenderer.PRESET_CLEAR);
        shape = prefs.getInt("shape", IconRenderer.SHAPE_SQUIRCLE);

        ImageView backdrop = findViewById(R.id.backdrop);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        backdrop.setImageBitmap(AuroraPainter.paint(metrics.widthPixels, metrics.heightPixels));

        subtitle = findViewById(R.id.subtitle);
        search = findViewById(R.id.search);

        RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 4));
        adapter = new IconAdapter(this);
        grid.setAdapter(adapter);

        presetRow = findViewById(R.id.preset_row);
        shapeRow = findViewById(R.id.shape_row);
        buildPresetChips();
        buildShapeChips();

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
                updateSubtitle();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        findViewById(R.id.btn_export).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportAll();
            }
        });

        findViewById(R.id.btn_wallpaper).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmWallpaper();
            }
        });

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppItem> apps = AppRepository.load(MainActivity.this);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        adapter.submit(apps);
                        updateSubtitle();
                    }
                });
            }
        }).start();
    }

    private TextView makeChip(String text, boolean selected) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(13f);
        chip.setGravity(Gravity.CENTER);
        chip.setTextColor(Color.WHITE);
        chip.setBackgroundResource(R.drawable.bg_chip);
        chip.setSelected(selected);
        chip.setAlpha(selected ? 1f : 0.62f);
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (14 * density);
        int padV = (int) (8 * density);
        chip.setPadding(padH, padV, padH, padV);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = (int) (8 * density);
        chip.setLayoutParams(params);
        return chip;
    }

    private void refreshChips(LinearLayout row, int selectedIndex) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            boolean active = i == selectedIndex;
            child.setSelected(active);
            child.setAlpha(active ? 1f : 0.62f);
        }
    }

    private void buildPresetChips() {
        presetRow.removeAllViews();
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            final int index = i;
            TextView chip = makeChip(PRESET_NAMES[i], i == preset);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    preset = index;
                    refreshChips(presetRow, preset);
                    applyStyle();
                }
            });
            presetRow.addView(chip);
        }
    }

    private void buildShapeChips() {
        shapeRow.removeAllViews();
        for (int i = 0; i < SHAPE_NAMES.length; i++) {
            final int index = i;
            TextView chip = makeChip(SHAPE_NAMES[i], i == shape);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shape = index;
                    refreshChips(shapeRow, shape);
                    applyStyle();
                }
            });
            shapeRow.addView(chip);
        }
    }

    private void applyStyle() {
        adapter.setStyle(preset, shape);
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putInt("preset", preset)
                .putInt("shape", shape)
                .apply();
    }

    private void updateSubtitle() {
        int shown = adapter.getCount();
        int total = adapter.getTotal();
        if (total == 0) {
            subtitle.setText(R.string.loading);
        } else if (shown == total) {
            subtitle.setText(total + " apps  ·  by @whoisfadi");
        } else {
            subtitle.setText(shown + " of " + total + " apps");
        }
    }

    @Override
    public void onIconClick(final AppItem item) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_preview, null);
        final ImageView preview = view.findViewById(R.id.preview_image);
        TextView name = view.findViewById(R.id.preview_name);
        TextView pkg = view.findViewById(R.id.preview_pkg);

        name.setText(item.label);
        pkg.setText(item.pkg);

        final AlertDialog dialog = new AlertDialog.Builder(this).setView(view).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                Bitmap source = IconRenderer.drawableToBitmap(item.icon, 512);
                final Bitmap rendered = IconRenderer.render(source, 512, preset, shape);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        preview.setImageBitmap(rendered);
                    }
                });
            }
        }).start();

        view.findViewById(R.id.btn_save).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                withStorage(new Runnable() {
                    @Override
                    public void run() {
                        saveSingle(item, true, dialog);
                    }
                });
            }
        });

        view.findViewById(R.id.btn_share).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final int currentPreset = preset;
                final int currentShape = shape;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Bitmap source = IconRenderer.drawableToBitmap(item.icon, 512);
                            Bitmap rendered = IconRenderer.render(source, 512, currentPreset, currentShape);
                            final Uri uri = ExportHelper.saveToCache(
                                    MainActivity.this, rendered, ExportHelper.fileName(item.pkg));
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    shareUri(uri);
                                }
                            });
                        } catch (final Exception e) {
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    toast("Could not share: " + e.getMessage());
                                }
                            });
                        }
                    }
                }).start();
            }
        });
    }

    private void saveSingle(final AppItem item, final boolean closeDialog, final AlertDialog dialog) {
        final int currentPreset = preset;
        final int currentShape = shape;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Bitmap source = IconRenderer.drawableToBitmap(item.icon, 512);
                    Bitmap rendered = IconRenderer.render(source, 512, currentPreset, currentShape);
                    ExportHelper.savePng(
                            MainActivity.this, rendered, ExportHelper.fileName(item.pkg));
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            toast("Saved to Pictures/LiquidGlass");
                            if (closeDialog && dialog != null) {
                                dialog.dismiss();
                            }
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            toast("Save failed: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void shareUri(Uri uri) {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("image/png");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, getString(R.string.share)));
    }

    private void confirmWallpaper() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper)
                .setMessage(R.string.wallpaper_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.wallpaper_set, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        applyWallpaper();
                    }
                })
                .show();
    }

    private void applyWallpaper() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        Bitmap bitmap = AuroraPainter.paint(metrics.widthPixels, metrics.heightPixels);
        try {
            WallpaperManager.getInstance(this).setBitmap(bitmap);
            toast("Wallpaper applied");
        } catch (Exception e) {
            toast("Could not set the wallpaper");
        }
    }

    private void withStorage(final Runnable action) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                || checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED) {
            action.run();
            return;
        }
        pendingAction = action;
        requestPermissions(
                new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                REQUEST_STORAGE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_STORAGE) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (pendingAction != null) {
                pendingAction.run();
            }
        } else {
            toast("Storage permission is needed to save icons");
        }
        pendingAction = null;
    }

    private void exportAll() {
        final List<AppItem> items = adapter.snapshot();
        if (items.isEmpty()) {
            toast("No icons to export yet");
            return;
        }
        withStorage(new Runnable() {
            @Override
            public void run() {
                runExport(items);
            }
        });
    }

    private void runExport(final List<AppItem> items) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (22 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        final TextView status = new TextView(this);
        status.setText("Rendering " + items.size() + " icons...");
        status.setTextSize(14f);

        final ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(items.size());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = pad;

        box.addView(status);
        box.addView(bar, params);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box)
                .setCancelable(false)
                .create();
        dialog.show();

        final int exportPreset = preset;
        final int exportShape = shape;

        new Thread(new Runnable() {
            @Override
            public void run() {
                int saved = 0;
                for (int i = 0; i < items.size(); i++) {
                    AppItem item = items.get(i);
                    try {
                        Bitmap source = IconRenderer.drawableToBitmap(item.icon, 512);
                        Bitmap rendered = IconRenderer.render(source, 512, exportPreset, exportShape);
                        ExportHelper.savePng(
                                MainActivity.this, rendered, ExportHelper.fileName(item.pkg));
                        saved++;
                    } catch (Exception ignored) {
                    }
                    final int done = i + 1;
                    final int total = saved;
                    if (done % 4 == 0 || done == items.size()) {
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                bar.setProgress(done);
                                status.setText(total + " / " + done + " saved");
                            }
                        });
                    }
                }
                final int total = saved;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        toast(total + " icons saved to Pictures/LiquidGlass");
                    }
                });
            }
        }).start();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
