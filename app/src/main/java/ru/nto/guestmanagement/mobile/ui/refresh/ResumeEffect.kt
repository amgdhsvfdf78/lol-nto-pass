package ru.nto.guestmanagement.mobile.ui.refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun ResumeEffect(onResume: () -> Unit) {


      val owner = LocalLifecycleOwner.current
      val latest = rememberUpdatedState(onResume)
      DisposableEffect(owner) {
          val observer = LifecycleEventObserver { _, event ->
                 if (event == Lifecycle.Event.ON_RESUME) {
                            latest.value()
                   }
                }

          owner.lifecycle.addObserver(observer)

          onDispose {
          owner.lifecycle.removeObserver(observer)
        }
    }
}

