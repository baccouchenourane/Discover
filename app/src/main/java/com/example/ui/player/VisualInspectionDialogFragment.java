package com.example.ui.player;

import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.example.data.model.VisualResource;
import com.example.databinding.DialogVisualInspectionBinding;
import com.example.ui.DiscoverViewModel;
import com.example.utils.FormatUtils;
import java.util.Locale;

/**
 * Boîte de dialogue modale affichant un visuel documentaire en haute résolution
 * avec sa description, sa source, son crédit, sa licence et le bouton « Aller à ce moment ».
 */
public class VisualInspectionDialogFragment extends DialogFragment {

    @Nullable
    private DialogVisualInspectionBinding binding;
    private DiscoverViewModel discoverViewModel;

    @NonNull
    public static VisualInspectionDialogFragment newInstance() {
        return new VisualInspectionDialogFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = DialogVisualInspectionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            int width = Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f);
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        if (binding != null) {
            binding.inspectionCloseButton.setOnClickListener(v -> dismissAllowingStateLoss());
        }

        discoverViewModel.getInspectedVisual().observe(getViewLifecycleOwner(), visual -> {
            if (visual == null) {
                dismissAllowingStateLoss();
                return;
            }
            bindVisual(visual);
        });
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (discoverViewModel != null && discoverViewModel.getInspectedVisual().getValue() != null) {
            discoverViewModel.inspectVisual(null);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void bindVisual(@NonNull VisualResource visual) {
        if (binding == null) {
            return;
        }
        binding.inspectionTimestampText.setText(FormatUtils.formatSeconds(visual.timestamp));
        binding.inspectionTypeText.setText(capitalizeFirst(visual.type));

        int resId = FormatUtils.resolveDrawableId(requireContext(), visual.file_path);
        if (resId != 0) {
            Glide.with(binding.inspectionImageView)
                    .load(resId)
                    .centerCrop()
                    .into(binding.inspectionImageView);
        }
        binding.inspectionImageView.setContentDescription(visual.title);
        binding.inspectionTitleText.setText(visual.title);
        binding.inspectionDescriptionText.setText(visual.description);
        binding.inspectionSourceText.setText(visual.source);
        binding.inspectionCreditLicenseText.setText(
                "Crédit : " + visual.credit + " • Licence : " + visual.license
        );

        if (!visual.sourceUrl.trim().isEmpty()) {
            binding.inspectionSourceUrlContainer.setVisibility(View.VISIBLE);
            binding.inspectionSourceUrlText.setPaintFlags(
                    binding.inspectionSourceUrlText.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG
            );
            binding.inspectionSourceUrlText.setText(visual.sourceUrl);
            binding.inspectionSourceUrlContainer.setOnClickListener(v -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(visual.sourceUrl));
                    startActivity(intent);
                } catch (Exception ignored) {
                }
            });
        } else {
            binding.inspectionSourceUrlContainer.setVisibility(View.GONE);
        }

        binding.inspectionJumpButton.setText(
                "Aller à ce moment (" + FormatUtils.formatSeconds(visual.timestamp) + ")"
        );
        binding.inspectionJumpButton.setOnClickListener(v -> {
            discoverViewModel.jumpToVisualTimestamp(visual);
            dismissAllowingStateLoss();
        });
    }

    @NonNull
    private static String capitalizeFirst(@NonNull String value) {
        if (value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase(Locale.FRENCH) + value.substring(1);
    }
}
