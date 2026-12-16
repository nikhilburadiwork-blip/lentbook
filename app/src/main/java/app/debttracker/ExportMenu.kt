package app.debttracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import java.time.LocalDate

class Export(val pdf: () -> Unit, val csv: () -> Unit)

/** Asks where to save, then writes the file. Covers everyone when [person] is null. */
@Composable
fun rememberExport(model: AppModel, person: String?): Export {
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { model.writePdf(it, person) }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { model.writeCsv(it, person) }
    }
    val who = person?.filter { it.isLetterOrDigit() || it == ' ' }?.trim()?.replace(' ', '-')?.ifEmpty { null }
    val file = listOfNotNull("debts", who, LocalDate.now().toString()).joinToString("-")
    return Export(pdf = { pdf.launch("$file.pdf") }, csv = { csv.launch("$file.csv") })
}

@Composable
fun ExportItems(export: Export, close: () -> Unit) {
    DropdownMenuItem(text = { Text("Download PDF") }, onClick = { close(); export.pdf() })
    DropdownMenuItem(text = { Text("Download CSV") }, onClick = { close(); export.csv() })
}

/** Shows short messages from the model, such as "PDF saved". */
@Composable
fun Messages(model: AppModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.message) {
        model.message?.let { snackbar.showSnackbar(it); model.message = null }
    }
    SnackbarHost(snackbar)
}
