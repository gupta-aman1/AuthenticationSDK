package com.example.core.localization

import androidx.compose.runtime.Composable
import com.example.core.R
import com.example.core.model.StateModel

/**
 * Names shown for the states, by GST state code. Only for the screen: bills and
 * the database keep using [StateModel.stateName].
 */
private val STATE_LABELS = mapOf(
    "01" to R.string.state_jammu_and_kashmir,
    "02" to R.string.state_himachal_pradesh,
    "03" to R.string.state_punjab,
    "04" to R.string.state_chandigarh,
    "05" to R.string.state_uttarakhand,
    "06" to R.string.state_haryana,
    "07" to R.string.state_delhi,
    "08" to R.string.state_rajasthan,
    "09" to R.string.state_uttar_pradesh,
    "10" to R.string.state_bihar,
    "11" to R.string.state_sikkim,
    "12" to R.string.state_arunachal_pradesh,
    "13" to R.string.state_nagaland,
    "14" to R.string.state_manipur,
    "15" to R.string.state_mizoram,
    "16" to R.string.state_tripura,
    "17" to R.string.state_meghalaya,
    "18" to R.string.state_assam,
    "19" to R.string.state_west_bengal,
    "20" to R.string.state_jharkhand,
    "21" to R.string.state_odisha,
    "22" to R.string.state_chhattisgarh,
    "23" to R.string.state_madhya_pradesh,
    "24" to R.string.state_gujarat,
    "26" to R.string.state_dadra_nagar_haveli_daman_diu,
    "27" to R.string.state_maharashtra,
    "28" to R.string.state_andhra_pradesh,
    "29" to R.string.state_karnataka,
    "30" to R.string.state_goa,
    "31" to R.string.state_lakshadweep,
    "32" to R.string.state_kerala,
    "33" to R.string.state_tamil_nadu,
    "34" to R.string.state_puducherry,
    "35" to R.string.state_andaman_and_nicobar,
    "36" to R.string.state_telangana,
    "37" to R.string.state_andhra_pradesh_old,
    "38" to R.string.state_ladakh
)

/** Null for a state that is not in the app's own list, such as one from an old bill. */
val StateModel.label: UiText? get() = STATE_LABELS[stateCode]?.let { UiText(it) }

@Composable
fun StateModel.displayName(): String = label?.asString() ?: stateName
