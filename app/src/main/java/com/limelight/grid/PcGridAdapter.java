package com.limelight.grid;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.limelight.PcView;
import com.limelight.R;
import com.limelight.computers.CableLink;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.Collections;
import java.util.Comparator;

public class PcGridAdapter extends GenericGridAdapter<PcView.ComputerObject> {

    public PcGridAdapter(Context context, PreferenceConfiguration prefs) {
        super(context, getLayoutIdForPreferences(prefs));
    }

    private static int getLayoutIdForPreferences(PreferenceConfiguration prefs) {
        return R.layout.pc_grid_item;
    }

    public void updateLayoutWithPreferences(Context context, PreferenceConfiguration prefs) {
        // This will trigger the view to reload with the new layout
        setLayoutId(getLayoutIdForPreferences(prefs));
    }

    public void addComputer(PcView.ComputerObject computer) {
        itemList.add(computer);
        sortList();
    }

    private void sortList() {
        Collections.sort(itemList, new Comparator<PcView.ComputerObject>() {
            @Override
            public int compare(PcView.ComputerObject lhs, PcView.ComputerObject rhs) {
                return lhs.details.name.toLowerCase().compareTo(rhs.details.name.toLowerCase());
            }
        });
    }

    public boolean removeComputer(PcView.ComputerObject computer) {
        return itemList.remove(computer);
    }

    @Override
    public void populateView(View parentView, ImageView imgView, RelativeLayout gridMask, ProgressBar prgView, TextView txtView, ImageView overlayView, PcView.ComputerObject obj) {
        // Prancheta: cartão de papel para PC pronto, contorno para os outros
        Context ctx = parentView.getContext();
        boolean online = obj.details.state == ComputerDetails.State.ONLINE;
        boolean unpaired = online && obj.details.pairState == PairingManager.PairState.NOT_PAIRED;
        boolean ready = online && !unpaired;
        int ink = ctx.getResources().getColor(R.color.ink);
        int paper = ctx.getResources().getColor(R.color.paper);
        int muted = ctx.getResources().getColor(R.color.muted);

        parentView.setBackgroundResource(ready ? R.drawable.pr_card_paper : R.drawable.pr_card_outline_touch);

        TextView status = parentView.findViewById(R.id.grid_status);
        TextView hint = parentView.findViewById(R.id.grid_hint);
        TextView action = parentView.findViewById(R.id.grid_action);

        String statusText;
        String hintText;
        String actionText;
        if (obj.details.state == ComputerDetails.State.UNKNOWN) {
            statusText = "Procurando…";
            hintText = "Conferindo se o PC está ligado.";
            actionText = "Aguarde";
        } else if (obj.details.state == ComputerDetails.State.OFFLINE) {
            statusText = "Desligado";
            hintText = "Ligue o PC e abra o Sunshine. Toque e segure para mais opções.";
            actionText = "Tentar de novo";
        } else if (unpaired) {
            statusText = "Não pareado";
            hintText = "Toque para parear e digite o PIN no Sunshine.";
            actionText = "Parear  →";
        } else {
            CableLink.Kind link = obj.details.activeAddress == null ? null :
                    CableLink.kindOf(obj.details.activeAddress.address);
            statusText = link == null ? "Pronto" : link == CableLink.Kind.CABLE ? "Pronto · cabo" : "Pronto · Wi-Fi";
            hintText = "Só a caneta desenha. A palma fica fora do PC.";
            actionText = "Abrir programas  →";
        }

        if (status != null) {
            status.setText("● " + statusText);
            status.setTextColor(ready ? ink : muted);
        }
        if (hint != null) {
            hint.setText(hintText);
            hint.setTextColor(ready ? ctx.getResources().getColor(R.color.muted_on_paper) : muted);
        }
        if (action != null) {
            action.setText(actionText);
            action.setBackgroundResource(ready ? R.drawable.pr_pill_ink : R.drawable.pr_pill_outline);
            action.setTextColor(paper);
        }

        txtView.setText(obj.details.name);
        txtView.setTextColor(ready ? ink : paper);
        txtView.setAlpha(1.0f);

        imgView.setImageResource(R.drawable.ic_computer);
        imgView.setColorFilter(ready ? ink : paper);
        imgView.setAlpha(ready ? 1.0f : 0.5f);

        prgView.setVisibility(obj.details.state == ComputerDetails.State.UNKNOWN ? View.VISIBLE : View.INVISIBLE);
        if (prgView.getIndeterminateDrawable() != null) {
            prgView.getIndeterminateDrawable().setTint(paper);
        }

        if (obj.details.state == ComputerDetails.State.OFFLINE) {
            overlayView.setImageResource(R.drawable.ic_pc_offline);
            overlayView.setColorFilter(paper);
            overlayView.setAlpha(0.6f);
            overlayView.setVisibility(View.VISIBLE);
        }
        else if (unpaired) {
            overlayView.setImageResource(R.drawable.ic_lock);
            overlayView.setColorFilter(paper);
            overlayView.setAlpha(1.0f);
            overlayView.setVisibility(View.VISIBLE);
        }
        else {
            overlayView.setVisibility(View.GONE);
        }
    }
}
