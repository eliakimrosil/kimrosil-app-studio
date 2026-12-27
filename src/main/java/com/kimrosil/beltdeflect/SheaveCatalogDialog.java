package com.kimrosil.beltdeflect;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public class SheaveCatalogDialog extends Dialog {

    public interface OnSheaveSelectedListener {
        void onSheaveSelected(double pitchDiaMm, String profile);
    }

    private final DatabaseHelper dbHelper;
    private final OnSheaveSelectedListener listener;

    public SheaveCatalogDialog(Context context, DatabaseHelper helper, OnSheaveSelectedListener listener) {
        super(context);
        this.dbHelper = helper;
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_sheave_catalog);

        ListView listView = findViewById(R.id.lvSheaves);
        Button btnClose = findViewById(R.id.btnCloseCatalog);

        final List<DatabaseHelper.SheaveRecord> sheaves = dbHelper.getSheaveCatalog();

        ArrayAdapter<DatabaseHelper.SheaveRecord> adapter = new ArrayAdapter<DatabaseHelper.SheaveRecord>(
                getContext(), android.R.layout.simple_list_item_2, android.R.id.text1, sheaves) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                TextView text1 = v.findViewById(android.R.id.text1);
                TextView text2 = v.findViewById(android.R.id.text2);

                DatabaseHelper.SheaveRecord r = getItem(position);
                if (r != null) {
                    text1.setText(String.format(Locale.US, "%s (%s)", r.code, r.profile));
                    text1.setTextColor(getContext().getResources().getColor(R.color.m3_on_surface));
                    text2.setText(String.format(Locale.US, "Pitch Diameter: %.1f mm (%.2f in)", r.pitchMm, r.pitchMm / 25.4));
                    text2.setTextColor(getContext().getResources().getColor(R.color.m3_on_surface_variant));
                }
                return v;
            }
        };

        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                DatabaseHelper.SheaveRecord item = sheaves.get(position);
                if (listener != null) {
                    listener.onSheaveSelected(item.pitchMm, item.profile);
                }
                dismiss();
            }
        });

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
    }
}