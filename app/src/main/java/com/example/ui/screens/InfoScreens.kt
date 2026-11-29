package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.RadarAppLogo
import com.example.ui.theme.radarAtmosphereBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .radarAtmosphereBackground()
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.about_title)) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("about_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back_desc)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent
            ),
            modifier = Modifier.statusBarsPadding()
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadarAppLogo(sizeDp = 58)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_version_value,
                                        BuildConfig.VERSION_NAME,
                                        BuildConfig.VERSION_CODE
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                item {
                    InfoSectionCard(
                        heading = "WebView Odaklı Yardımcı Uygulama",
                        body = "eShop Radar, canlı eShop-Prices web sitesi (https://eshop-prices.com) üzerine inşa edilmiş yerel bir Android yardımcı uygulamasıdır. Mağaza gezinme deneyimi, sitenin özgün tasarımını değiştirmeden veya veri kazıma yapmadan güçlendirilmiş Android WebView içinde çalışır."
                    )
                }

                item {
                    InfoSectionCard(
                        heading = "Yerel Android Özellikleri",
                        body = "Room Veritabanı ile hedef bütçeli ve kategorili favori listesi oluşturun, önemli oyunları sabitleyin, eShop-Prices üzerinde hızlı arama ve kategori geçişi yapın, Jetpack DataStore ile tema ve para biriminizi özelleştirin ve WorkManager bildirim tercihlerinizi yönetin."
                    )
                }

                item {
                    InfoSectionCard(
                        heading = "Bağımsız Uygulama Bildirimi",
                        body = "eShop Radar bağımsız bir mobil yardımcı istemcidir; Nintendo veya eShop-Prices ile resmi bir bağlantısı yoktur. Tüm ticari markalar ve fiyat bilgileri ilgili sahiplerine aittir."
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .radarAtmosphereBackground()
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.privacy_title)) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("privacy_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back_desc)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent
            ),
            modifier = Modifier.statusBarsPadding()
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    InfoSectionCard(
                        heading = "Cihaz İçi Yerel Depolama",
                        body = "Kayıtlı favorileriniz, hedef bütçe notlarınız, son görüntülenen oyun bağlantıları, bildirim geçmişiniz ve uygulama tercihleriniz Android Room ve Jetpack DataStore kullanılarak yalnızca cihazınızda saklanır. Kişisel listeleriniz harici bir sunucuya yüklenmez."
                    )
                }

                item {
                    InfoSectionCard(
                        heading = "WebView Oturumları ve Çerezler",
                        body = "eShop sekmesinde gezinirken Android WebView, site tercihlerinin ve oturumların doğal şekilde çalışması için standart çerezleri ve DOM depolamasını cihazınızda tutar. Bağlantınız doğrudan https://eshop-prices.com adresine yapılır."
                    )
                }

                item {
                    InfoSectionCard(
                        heading = "Güvenlik Önlemleri",
                        body = "eShop Radar HTTPS sertifika doğrulamasını zorunlu kılar ve SSL hatalarını asla atlamaz. Web içeriğine açık JavaScript köprüleri sunulmaz, veri kazıma betikleri enjekte edilmez ve harici bağlantılar güvenli şekilde sistem tarayıcınızda açılır."
                    )
                }

                item {
                    InfoSectionCard(
                        heading = "İzinler",
                        body = "eShop-Prices'ı yüklemek için yalnızca standart ağ erişimi (INTERNET ve ACCESS_NETWORK_STATE) kullanılır. Android 13 ve üzeri sürümlerde bildirim izni isteğe bağlıdır ve yalnızca fiyat uyarısı tercihlerini açtığınızda istenir."
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoSectionCard(
    heading: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
