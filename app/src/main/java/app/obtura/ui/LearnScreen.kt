package app.obtura.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.obtura.R

private val learnTopics = listOf(
    Topic(R.string.l_exposure_title, R.string.l_exposure_body),
    Topic(R.string.l_aperture_title, R.string.l_aperture_body),
    Topic(R.string.l_shutter_title, R.string.l_shutter_body),
    Topic(R.string.l_iso_title, R.string.l_iso_body),
    Topic(R.string.l_ev_title, R.string.l_ev_body),
    Topic(R.string.l_meter_title, R.string.l_meter_body),
    Topic(R.string.l_focal_title, R.string.l_focal_body),
    Topic(R.string.l_dof_title, R.string.l_dof_body),
    Topic(R.string.l_rangefinder_title, R.string.l_rangefinder_body),
    Topic(R.string.l_film_title, R.string.l_film_body),
    Topic(R.string.l_compare_title, R.string.l_compare_body),
)

@Composable
fun LearnScreen() {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Hint(stringResource(R.string.learn_intro))
        Hint(stringResource(R.string.d_drag))
        learnTopics.forEachIndexed { i, t -> TopicCard(t, startOpen = i == 0) }
        Hint(stringResource(R.string.learn_sources))
    }
}
