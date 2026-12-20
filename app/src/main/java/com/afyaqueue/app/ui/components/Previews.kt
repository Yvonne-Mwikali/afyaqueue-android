package com.afyaqueue.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.afyaqueue.app.ui.theme.AfyaQueueTheme
import com.afyaqueue.app.ui.theme.Spacing
import com.afyaqueue.app.ui.theme.Mdi

/** Design-system sampler for Android Studio previews (light and dark). */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun DesignSystemPreview() {
    AfyaQueueTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(Spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(Spacing.sectionGap),
        ) {
            BrandWordmark()
            HeroCard {
                Eyebrow("Next appointment")
                Text("General Consultation", style = MaterialTheme.typography.titleLarge)
                SummaryBox(listOf(Mdi.CalendarMonthOutline to "Tue, 14 Oct · 10:30 AM", Mdi.OfficeBuildingOutline to "In-clinic visit"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatusPill("Upcoming")
                StatusPill("In queue", Tone.Accent)
                StatusPill("Checked in", Tone.Success)
                StatusPill("Missed", Tone.Muted)
            }
            GroupedList("Account") {
                ListRow("Email", subtitle = "patient@example.com", icon = Mdi.EmailOutline, onClick = {})
            }
            FormField("Email", "", {}, Mdi.EmailOutline)
            PrimaryButton("Confirm Booking", {}, icon = Mdi.CalendarMonthOutline)
            SecondaryButton("Reschedule", {})
        }
    }
}
