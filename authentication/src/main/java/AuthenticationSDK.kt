import androidx.compose.runtime.Composable
import com.example.authentication.presentation.LoginScreen

object AuthenticationSDK
{

    @Composable
    fun LoginPageEntry(
        onSuccess: () -> Unit
    ) {
        LoginScreen(
            onLoginSuccess = onSuccess
        )
    }
}