package com.example.hemaremobile

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Ponto de partida do Hilt: é daqui que nascem as dependências que o app inteiro compartilha. */
@HiltAndroidApp
class HemareApp : Application()
