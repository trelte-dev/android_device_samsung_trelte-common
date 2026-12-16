package org.ardentos.parts;

import androidx.fragment.app.Fragment;

public class ProximityActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new ProximityFragment();
    }
}
