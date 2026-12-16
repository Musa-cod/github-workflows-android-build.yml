package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch

private data class OnboardingPage(
  val titleRes: Int,
  val descRes: Int,
  val imageRes: Int,
)

@Composable
fun OnboardingScreen(
  onFinish: () -> Unit,
) {
  val pages =
    listOf(
      OnboardingPage(
        R.string.onboarding_title_1,
        R.string.onboarding_desc_1,
        R.drawable.img_onboarding_vault_1797415649191,
      ),
      OnboardingPage(
        R.string.onboarding_title_2,
        R.string.onboarding_desc_2,
        R.drawable.img_empty_notes_1797415648865,
      ),
      OnboardingPage(
        R.string.onboarding_title_3,
        R.string.onboarding_desc_3,
        R.drawable.img_onboarding_vault_1797415649191,
      ),
    )

  val pagerState = rememberPagerState(pageCount = { pages.size })
  val scope = rememberCoroutineScope()

  Scaffold { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = onFinish,
          modifier = Modifier.testTag("onboarding_skip_button"),
        ) {
          Text(stringResource(R.string.onboarding_skip))
        }
      }

      HorizontalPager(
        state = pagerState,
        modifier = Modifier.weight(1f).widthIn(max = 560.dp),
      ) { index ->
        val page = pages[index]
        Column(
          modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Image(
            painter = painterResource(id = page.imageRes),
            contentDescription = stringResource(page.titleRes),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop,
          )
          Spacer(modifier = Modifier.height(32.dp))
          Text(
            text = stringResource(page.titleRes),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(page.descRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 16.dp),
      ) {
        repeat(pages.size) { idx ->
          val active = pagerState.currentPage == idx
          Box(
            modifier =
              Modifier
                .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
                .clip(CircleShape)
                .background(
                  if (active) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
          )
        }
      }

      val isLast = pagerState.currentPage == pages.lastIndex
      Button(
        onClick = {
          if (isLast) onFinish()
          else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
        },
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .height(52.dp)
            .testTag("onboarding_next_button"),
      ) {
        Text(
          text =
            if (isLast) stringResource(R.string.onboarding_get_started)
            else stringResource(R.string.onboarding_next)
        )
      }
    }
  }
}
