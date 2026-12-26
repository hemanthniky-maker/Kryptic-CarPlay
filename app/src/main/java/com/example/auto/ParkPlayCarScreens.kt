package com.example.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.ParkPlayApp
import com.example.R
import com.example.data.BookmarkEntity
import com.example.util.UrlUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Main Android Auto screen showing the live ParkPlay WebView surface
 * with compact icon-only controls within Car App Library limits.
 */
class ParkPlayCarBrowserScreen(
    carContext: CarContext,
    private val surfaceController: ParkPlayCarSurfaceController
) : Screen(carContext) {

    init {
        surfaceController.onStateChanged = { invalidate() }
    }

    override fun onGetTemplate(): Template {
        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_back))
                    .setOnClickListener { surfaceController.goBack() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_fullscreen))
                    .setOnClickListener { surfaceController.toggleExpandVideo() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(
                        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_shield))
                            .setTint(
                                if (surfaceController.isAdShieldOn) CarColor.GREEN else CarColor.DEFAULT
                            )
                            .build()
                    )
                    .setOnClickListener { surfaceController.toggleAdShield() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_menu))
                    .setOnClickListener {
                        screenManager.push(ParkPlayCarMenuScreen(carContext, surfaceController))
                    }
                    .build()
            )
            .build()

        val builder = NavigationTemplate.Builder()
            .setActionStrip(actionStrip)

        // MapActionStrip requires Car App API Level 4+
        if (carContext.carAppApiLevel >= 4) {
            val mapActionStrip = ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setIcon(carIcon(R.drawable.ic_car_home))
                        .setOnClickListener { surfaceController.loadUrl(UrlUtils.YOUTUBE_MOBILE_URL) }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setIcon(carIcon(R.drawable.ic_car_search))
                        .setOnClickListener {
                            screenManager.push(ParkPlayCarSearchScreen(carContext, surfaceController))
                        }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setIcon(carIcon(R.drawable.ic_car_reload))
                        .setOnClickListener { surfaceController.reload() }
                        .build()
                )
                .build()
            builder.setMapActionStrip(mapActionStrip)
        }

        return builder.build()
    }

    private fun carIcon(resId: Int): CarIcon {
        return CarIcon.Builder(IconCompat.createWithResource(carContext, resId)).build()
    }
}

/**
 * Android Auto menu listing saved ParkPlay bookmarks and quick playback toggles.
 */
class ParkPlayCarMenuScreen(
    carContext: CarContext,
    private val surfaceController: ParkPlayCarSurfaceController
) : Screen(carContext) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var bookmarks: List<BookmarkEntity> = emptyList()

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        val app = carContext.applicationContext as? ParkPlayApp
        if (app != null) {
            scope.launch {
                bookmarks = app.container.repository.bookmarks.first()
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()

        listBuilder.addItem(
            Row.Builder()
                .setTitle("Search YouTube")
                .addText("Voice or keyboard search")
                .setOnClickListener {
                    screenManager.push(ParkPlayCarSearchScreen(carContext, surfaceController))
                }
                .build()
        )

        listBuilder.addItem(
            Row.Builder()
                .setTitle(if (surfaceController.isAdShieldOn) "Ad Shield: ON" else "Ad Shield: OFF")
                .addText("Tap to toggle ad & tracker blocking")
                .setOnClickListener {
                    surfaceController.toggleAdShield()
                    invalidate()
                }
                .build()
        )

        listBuilder.addItem(
            Row.Builder()
                .setTitle(if (surfaceController.isDesktop) "Mode: Desktop" else "Mode: Mobile")
                .addText("Switch YouTube web player layout")
                .setOnClickListener {
                    surfaceController.toggleDesktopMode()
                    screenManager.pop()
                }
                .build()
        )

        // Keep total rows safely within Android Auto 6-row host minimum limit
        bookmarks.take(3).forEach { bookmark ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(bookmark.title)
                    .addText(UrlUtils.extractHost(bookmark.url))
                    .setOnClickListener {
                        surfaceController.loadUrl(bookmark.url)
                        screenManager.pop()
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setTitle("ParkPlay")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}

/**
 * Android Auto SearchTemplate allowing keyboard or voice YouTube searches right on the head unit.
 */
class ParkPlayCarSearchScreen(
    carContext: CarContext,
    private val surfaceController: ParkPlayCarSurfaceController
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) = Unit

            override fun onSearchSubmitted(searchText: String) {
                if (searchText.isNotBlank()) {
                    surfaceController.loadUrl(searchText)
                    screenManager.popToRoot()
                }
            }
        }

        return SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint("Search YouTube or enter URL")
            .setShowKeyboardByDefault(true)
            .build()
    }
}
