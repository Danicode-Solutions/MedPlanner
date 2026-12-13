package com.medplanner.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.medplanner.ui.comun.RecitesteCeasul
import com.medplanner.ui.persoane.EcranFisaPersoana
import com.medplanner.ui.persoane.EcranPersoane
import com.medplanner.ui.persoane.ModelFisa
import com.medplanner.ui.persoane.ModelPersoane
import com.medplanner.ui.tratament.RutaAsistent
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.Paza
import androidx.lifecycle.lifecycleScope
import com.medplanner.data.poze.CuratatorPoze
import com.medplanner.donatii.Donatii
import com.medplanner.data.sincronizare.Sincronizare
import javax.inject.Inject
import com.medplanner.ui.azi.RutaAzi
import com.medplanner.ui.configurare.ActivitateConfigurare
import com.medplanner.ui.configurare.citestePermisiuni
import com.medplanner.ui.sanatate.ActivitateSanatate
import com.medplanner.BuildConfig
import com.medplanner.R
import com.medplanner.domain.raport.htmlRaport
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.ModelIstoric
import com.medplanner.ui.istoric.genereazaPdf
import com.medplanner.ui.istoric.numeRaport
import com.medplanner.ui.istoric.trimitePdf
import com.medplanner.ui.setari.EcranSetari
import com.medplanner.ui.setari.ModelBackup
import com.medplanner.ui.setari.ModelDonatii
import com.medplanner.ui.setari.ModelSetari
import com.medplanner.ui.setari.ModelSincronizare
import com.medplanner.ui.setari.SectiuneAcestTelefon
import com.medplanner.ui.setari.SectiuneBackup
import com.medplanner.ui.setari.SectiuneDonatii
import com.medplanner.ui.setari.SectiuneSincronizare
import com.medplanner.ui.setari.numeArhiva
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ActivitatePrincipala : ComponentActivity() {

    @Inject lateinit var curatatorPoze: CuratatorPoze
    @Inject lateinit var motor: MotorAlarme
    @Inject lateinit var donatii: Donatii

    /**
     * Se reciteste la fiecare revenire in fata (vezi [onResume]): cine se intoarce
     * din ecranul de configurare nu mai trebuie sa vada bannerul, iar compozitia
     * nu stie singura ca permisiunile s-au schimbat.
     */
    private var permisiuniIncomplete by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        permisiuniIncomplete = !citestePermisiuni(this).totulEsteAcordat
        // Retragerea permisiunii de alarme exacte anuleaza alarma fara niciun
        // anunt. Daca de atunci nimic n-a repus-o, o repunem la deschidere.
        // Altfel `rearmeaza` vede ca e armata si nu face nimic.
        lifecycleScope.launch { runCatching { motor.rearmeaza("revenire in aplicatie") } }
        // Plata neconsumata e rambursata de Google dupa 3 zile: la fiecare revenire
        // cautam plati ramase, dar doar pe telefoanele pe care s-a inceput o donatie.
        // Ceilalti nu contacteaza Google Play decat daca deschid Setarile.
        donatii.laRevenire()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Si aici, nu doar in ReceptorSistem: la o instalare curata, fara
        // repornire, cainele de paza nu s-ar programa niciodata.
        runCatching { Paza.programeaza(this) }
        runCatching { Sincronizare.programeaza(this) }

        // Aici, si nu in ServiciiDoze.laPornire — care, in ciuda numelui, se
        // executa doar dupa o restaurare de backup. Repornirea telefonului
        // trece prin `laSchimbareDeTimp`, iar deschiderea aplicatiei nu chema
        // nimic. Curatatorul ar fi fost cod mort, iar capturile brute ale
        // camerei — cate doua megaocteti fiecare — s-ar fi adunat la nesfarsit.
        lifecycleScope.launch { runCatching { curatatorPoze.curata() } }

        // Bara de stare transparenta, cu pictograme deschise: antetul teal al
        // fiecarui ecran se intinde pana sus, ca in eGestiune3. Pe Android 15+
        // desenarea de la margine la margine e oricum impusa (targetSdk 36);
        // asa arata la fel si pe telefoanele mai vechi.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            TemaMedPlanner {
                val navController = rememberNavController()
                // Cerere de la „Primii pasi" (Azi): Persoane deschide singura dialogul
                // „Persoana noua". Se reseteaza dupa ce ecranul a preluat-o.
                var deschideDialogPersoana by remember { mutableStateOf(false) }
                // Cerere de la linkul „Susține MedPlanner" (Azi): Setari deruleaza la cardul
                // de donatii. Se reseteaza dupa ce ecranul a preluat-o.
                var deruleazaLaDonatii by remember { mutableStateOf(false) }
                val stareDonatiiGlobal by donatii.stare.collectAsState()
                Scaffold(
                    // Fara spatiu de sus: fiecare ecran are AntetEcran, care isi
                    // adauga singur inaltimea barei de stare sub fundalul teal.
                    // Jos, bara de navigatie isi trateaza singura marginea.
                    // Lateral da: cu telefonul culcat, bara de sistem si
                    // decupajul camerei stau pe margini si ar acoperi butoane.
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                    containerColor = MaterialTheme.colorScheme.background,
                    // Fara asta, tastatura acopera partea de jos a formularelor
                    // si nici derularea n-o mai poate aduce in vizor: incepand
                    // cu Android 15, o aplicatie cu targetSdk 35 sau mai mare
                    // primeste edge-to-edge din oficiu, iar fereastra nu se mai
                    // redimensioneaza cand se deschide tastatura. Scaffold-ul
                    // stie de barele de sistem, dar nu si de tastatura.
                    //
                    // Pe intreg Scaffold-ul, nu doar pe continut: asa urca si
                    // bara de jos, in loc sa ramana ascunsa sub tastatura si
                    // sa-si iroseasca inaltimea intr-un spatiu pe care nimeni
                    // nu-l vede.
                    modifier = Modifier.imePadding(),
                    bottomBar = { BaraDeJos(navController) },
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Destinatie.AZI.ruta,
                        modifier = Modifier.padding(padding),
                    ) {
                        composable(Destinatie.AZI.ruta) {
                            RutaAzi(
                                permisiuniIncomplete = permisiuniIncomplete,
                                laConfigurare = {
                                    startActivity(
                                        Intent(
                                            this@ActivitatePrincipala,
                                            ActivitateConfigurare::class.java,
                                        )
                                    )
                                },
                                laPersoanaNoua = {
                                    deschideDialogPersoana = true
                                    navController.mergiLaFila(Destinatie.PERSOANE)
                                },
                                aratSustinere = !stareDonatiiGlobal.aSustinut,
                                laSustinere = {
                                    deruleazaLaDonatii = true
                                    navController.mergiLaFila(Destinatie.SETARI)
                                },
                            )
                        }

                        composable(Destinatie.ISTORIC.ruta) {
                            val model: ModelIstoric = hiltViewModel()
                            RecitesteCeasul(model::reciteste)
                            EcranIstoricCuRaport(model = model, azi = LocalDate.now())
                        }
                        composable(
                            route = Rute.ISTORIC_PERSOANA,
                            arguments = listOf(
                                navArgument(Rute.ARG_PERSOANA_ID) { type = NavType.StringType }
                            ),
                        ) {
                            val model: ModelIstoric = hiltViewModel()
                            RecitesteCeasul(model::reciteste)
                            EcranIstoricCuRaport(
                                model = model,
                                azi = LocalDate.now(),
                                laInapoi = { navController.popBackStack() },
                            )
                        }

                        composable(Destinatie.PERSOANE.ruta) {
                            val model: ModelPersoane = hiltViewModel()
                            RecitesteCeasul(model::reciteste)
                            val persoane by model.stare.collectAsState()
                            EcranPersoane(
                                persoane = persoane,
                                laApasare = { navController.navigate(Rute.fisaPersoana(it)) },
                                laAdaugare = model::adauga,
                                laArhivare = { model.arhiveaza(it) },
                                laReactivare = { model.reactiveaza(it) },
                                deschideDialogulLaIntrare = deschideDialogPersoana,
                                laDialogDeschis = { deschideDialogPersoana = false },
                            )
                        }
                        composable(Destinatie.SETARI.ruta) {
                            val model: ModelSetari = hiltViewModel()
                            val durata by model.durataSunare.collectAsState()
                            val arhivate by model.arhivate.collectAsState()
                            EcranSetari(
                                permisiuniIncomplete = permisiuniIncomplete,
                                durataSunare = durata,
                                arhivate = arhivate,
                                versiune = BuildConfig.VERSION_NAME,
                                laDurataSunare = model::seteazaDurataSunare,
                                laConfigurare = {
                                    startActivity(
                                        Intent(
                                            this@ActivitatePrincipala,
                                            ActivitateConfigurare::class.java,
                                        )
                                    )
                                },
                                laSanatate = {
                                    startActivity(ActivitateSanatate.intent(this@ActivitatePrincipala))
                                },
                                laAutoTest = { model.porneșteAutoTest() },
                                laReactivare = { model.reactiveaza(it) },
                                deruleazaLaDonatii = deruleazaLaDonatii,
                                laDerulareFacuta = { deruleazaLaDonatii = false },
                                sectiuneBackup = {
                                    val modelBackup: ModelBackup = hiltViewModel()
                                    val stareBackup by modelBackup.stare.collectAsState()
                                    val context = LocalContext.current
                                    SectiuneBackup(
                                        stare = stareBackup,
                                        numeFisier = numeArhiva(LocalDate.now()),
                                        laExport = { uri ->
                                            context.contentResolver.openOutputStream(uri)
                                                ?.let(modelBackup::exporta)
                                        },
                                        laRestaurare = { uri ->
                                            context.contentResolver.openInputStream(uri)
                                                ?.let(modelBackup::restaureaza)
                                        },
                                        laInchidereMesaj = modelBackup::inchideMesajul,
                                    )
                                },
                                sectiuneDonatii = {
                                    val modelDonatii: ModelDonatii = hiltViewModel()
                                    val stareDonatii by modelDonatii.stare.collectAsState()
                                    SectiuneDonatii(
                                        stare = stareDonatii,
                                        laDonatie = { id ->
                                            modelDonatii.doneaza(this@ActivitatePrincipala, id)
                                        },
                                        laInchidereMesaj = modelDonatii::inchideMesajul,
                                    )
                                },
                                sectiuneSincronizare = {
                                    val modelSinc: ModelSincronizare = hiltViewModel()
                                    val stareSinc by modelSinc.stareEcran.collectAsState()
                                    SectiuneSincronizare(
                                        stare = stareSinc,
                                        laSincronizareAcum = { modelSinc.sincronizeazaAcum() },
                                    )
                                },
                                sectiuneAcestTelefon = {
                                    val telefon by model.acestTelefon.collectAsState()
                                    SectiuneAcestTelefon(
                                        stare = telefon,
                                        laNume = { model.redenumesteTelefonul(it) },
                                        laIngrijitor = { model.seteazaIngrijitor(it) },
                                    )
                                },
                            )
                        }
                        composable(
                            route = Rute.FISA_PERSOANA,
                            arguments = listOf(navArgument(Rute.ARG_ID) { type = NavType.StringType }),
                        ) { intrare ->
                            val model: ModelFisa = hiltViewModel()
                            RecitesteCeasul(model::reciteste)
                            val stare by model.stare.collectAsState()
                            val persoanaId = intrare.arguments?.getString(Rute.ARG_ID).orEmpty()
                            EcranFisaPersoana(
                                stare = stare,
                                laSalvare = { model.salveaza(it) },
                                laComutareActiv = { model.comutaActiv(it) },
                                laStergere = { model.sterge(it) },
                                laTratamentNou = {
                                    navController.navigate(Rute.tratamentNou(persoanaId))
                                },
                                laEditareTratament = {
                                    navController.navigate(Rute.tratamentEditare(it))
                                },
                                laIstoric = {
                                    navController.navigate(Rute.istoricPersoana(persoanaId))
                                },

                                laInapoi = { navController.popBackStack() },
                            )
                        }
                        composable(
                            route = Rute.ASISTENT_NOU,
                            arguments = listOf(
                                navArgument(Rute.ARG_PERSOANA_ID) {
                                    type = NavType.StringType
                                    defaultValue = ""
                                }
                            ),
                        ) { RutaAsistent(navController) }

                        composable(
                            route = Rute.ASISTENT_EDITARE,
                            arguments = listOf(navArgument(Rute.ARG_ID) { type = NavType.StringType }),
                        ) { RutaAsistent(navController) }
                    }
                }
            }
        }
    }
}

/**
 * Ecranul de Istoric plus lantul raportului: construiesteRaport() -> htmlRaport()
 * -> genereazaPdf() -> trimitePdf().
 *
 * Factorizat in afara `NavHost`-ului fiindca ruta cu si fara persoana
 * preselectata au nevoie de exact acelasi lant — doar `laInapoi` difera.
 */
@Composable
private fun EcranIstoricCuRaport(
    model: ModelIstoric,
    azi: LocalDate,
    laInapoi: (() -> Unit)? = null,
) {
    val stare by model.stare.collectAsState()
    val context = LocalContext.current
    val scop = rememberCoroutineScope()
    var seGenereazaRaport by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        EcranIstoric(
            stare = stare,
            azi = azi,
            laPersoana = model::filtreazaPersoana,
            laInterval = model::seteazaInterval,
            laInapoi = laInapoi,
            laRaport = {
                scop.launch {
                    seGenereazaRaport = true
                    val raport = model.construiesteRaport()
                    val fisier = raport?.let {
                        genereazaPdf(
                            context = context,
                            html = htmlRaport(it),
                            numeFisier = numeRaport(it.antet.numePersoana, it.antet.generatLa),
                        )
                    }
                    seGenereazaRaport = false

                    if (fisier != null) {
                        trimitePdf(context, fisier)
                    } else {
                        Toast.makeText(context, R.string.raport_esuat, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )

        // Indicatorul acopera ecranul cat timp WebView-ul randeaza HTML-ul in
        // PDF — pe un telefon modest poate dura cateva secunde, iar fara semn
        // vizibil utilizatorul apasa butonul a doua oara.
        if (seGenereazaRaport) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.raport_se_pregateste))
                }
            }
        }
    }
}

private val RUTE_DIN_PERSOANE = setOf(
    Rute.FISA_PERSOANA,
    Rute.ISTORIC_PERSOANA,
    Rute.ASISTENT_NOU,
    Rute.ASISTENT_EDITARE,
)

/** Trecerea la o fila a barei de jos, la fel de oriunde se cere (bara sau „Primii pasi"). */
private fun NavHostController.mergiLaFila(destinatie: Destinatie) {
    navigate(destinatie.ruta) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BaraDeJos(navController: NavHostController) {
    val intrare by navController.currentBackStackEntryAsState()
    val rutaCurenta = intrare?.destination?.route

    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Destinatie.entries.forEach { destinatie ->
                val eticheta = stringResource(destinatie.eticheta)
                NavigationBarItem(
                    // Fisa persoanei, istoricul ei si asistentul se deschid
                    // din fila Persoane, deci ea ramane aprinsa. Altfel, la
                    // revenirea pe Persoane, s-ar aprinde Istoric si atingerea
                    // ar parea sa nu fi mers.
                    selected = rutaCurenta == destinatie.ruta ||
                        (destinatie == Destinatie.PERSOANE && rutaCurenta in RUTE_DIN_PERSOANE),
                    onClick = {
                        // Fila e deja aprinsa: nu se intampla nimic. O revenire
                        // fortata la lista ar arunca asistentul de tratament
                        // (modelul lui sta pe intrarea din stiva) sau fisa
                        // nesalvata, fara sa intrebe.
                        val dejaAprinsa = destinatie == Destinatie.PERSOANE && rutaCurenta in RUTE_DIN_PERSOANE
                        if (!dejaAprinsa) navController.mergiLaFila(destinatie)
                    },
                    icon = {
                        Icon(
                            imageVector = destinatie.pictograma(),
                            contentDescription = null,
                            modifier = Modifier.semantics { contentDescription = eticheta },
                        )
                    },
                    label = { Text(eticheta) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Substituent(nume: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(nume)
    }
}
