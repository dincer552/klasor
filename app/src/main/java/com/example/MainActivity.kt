package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.db.AppDatabase
import com.example.data.repository.FolderRepository
import com.example.data.storage.LocalFileStorage
import com.example.ui.KlasorumApp
import com.example.ui.theme.KlasorumTheme
import com.example.ui.viewmodel.KlasorViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val storage = LocalFileStorage(applicationContext)
        val repository = FolderRepository(
            context = applicationContext,
            dao = database.folderDao(),
            storage = storage
        )
        val viewModel = ViewModelProvider(
            this,
            KlasorViewModel.Factory(repository)
        )[KlasorViewModel::class.java]

        setContent {
            KlasorumTheme {
                KlasorumApp(viewModel = viewModel)
            }
        }
    }
}
