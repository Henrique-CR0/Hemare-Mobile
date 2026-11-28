package com.example.hemaremobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hemaremobile.data.HemareStore
import com.example.hemaremobile.navigation.HemareRaiz
import com.example.hemaremobile.presentation.auth.AuthViewModel
import com.example.hemaremobile.ui.theme.HemareMobileTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var store: HemareStore

    private val auth: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val configuracaoViewModel: ConfiguracaoViewModel = viewModel()
            val configuracaoState by configuracaoViewModel.uiState.collectAsState()
            val densidade = LocalDensity.current

            CompositionLocalProvider(
                LocalDensity provides Density(densidade.density, densidade.fontScale * configuracaoState.escalaFonte)
            ) {
                HemareMobileTheme(
                    darkTheme = configuracaoState.temaEscuro,
                    altoContraste = configuracaoState.altoContraste
                ) {
                    HemareRaiz(configuracaoViewModel = configuracaoViewModel, store = store, auth = auth)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        auth.aoRetomar() // a sessão vale 1 hora, mesmo sem fechar o app
    }

    override fun onStop() {
        store.gravarAgora() // não depende dos 300 ms de espera se o app for fechado logo em seguida
        super.onStop()
    }
}
