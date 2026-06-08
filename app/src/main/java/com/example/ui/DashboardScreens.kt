package com.example.ui

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ActivityLog
import com.example.data.Task
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNavigation(viewModel: TaskViewModel) {
    var currentTab by remember { mutableStateOf("dashboard") } // "dashboard", "stats", "settings"
    
    val tasks by viewModel.allTasks.collectAsState()
    val logs by viewModel.allLogs.collectAsState()
    val stats = remember(tasks, logs) { viewModel.computeStats(tasks, logs) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }

    val nuclearTasksPending = remember(tasks) {
        tasks.filter { it.status == "PENDING" && it.insistence == "NUCLEAR" }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == "dashboard",
                    onClick = { currentTab = "dashboard" },
                    icon = { Icon(if (currentTab == "dashboard") Icons.Filled.Checklist else Icons.Outlined.Checklist, contentDescription = "Tareas") },
                    label = { Text("Tareas", style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Terracotta,
                        selectedTextColor = Charcoal,
                        indicatorColor = StoneGray
                    )
                )
                NavigationBarItem(
                    selected = currentTab == "stats",
                    onClick = { currentTab = "stats" },
                    icon = { Icon(if (currentTab == "stats") Icons.Filled.BarChart else Icons.Outlined.BarChart, contentDescription = "Estadísticas") },
                    label = { Text("Estadísticas", style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Terracotta,
                        selectedTextColor = Charcoal,
                        indicatorColor = StoneGray
                    )
                )
                NavigationBarItem(
                    selected = currentTab == "settings",
                    onClick = { currentTab = "settings" },
                    icon = { Icon(if (currentTab == "settings") Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = "Ajustes") },
                    label = { Text("Ajustes", style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Terracotta,
                        selectedTextColor = Charcoal,
                        indicatorColor = StoneGray
                    )
                )
            }
        },
        floatingActionButton = {
            if (currentTab == "dashboard") {
                ExtendedFloatingActionButton(
                    text = { Text("Nueva Tarea") },
                    icon = { Icon(Icons.Filled.Add, "Agregar Tarea", modifier = Modifier.size(24.dp)) },
                    onClick = { showCreateDialog = true },
                    containerColor = Terracotta,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_create_task")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (nuclearTasksPending.isNotEmpty()) {
                NuclearWarningBanner(nuclearTasksPending)
            }

            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) togetherWith
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow))
                },
                label = "MainTabs"
            ) { tab ->
                when (tab) {
                    "dashboard" -> DashboardTab(
                        viewModel = viewModel,
                        onEditTask = { taskToEdit = it }
                    )
                    "stats" -> StatsTab(stats = stats, logs = logs)
                    "settings" -> SettingsTab(viewModel = viewModel)
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateOrEditTaskDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, prio, insist, due ->
                viewModel.createTask(title, desc, prio, insist, due)
                showCreateDialog = false
            }
        )
    }

    if (taskToEdit != null) {
        CreateOrEditTaskDialog(
            taskToEdit = taskToEdit,
            onDismiss = { taskToEdit = null },
            onSave = { title, desc, prio, insist, due ->
                val prev = taskToEdit!!
                viewModel.updateTask(prev.copy(
                    title = title,
                    description = desc,
                    priority = prio,
                    insistence = insist,
                    dueDate = due
                ))
                taskToEdit = null
            }
        )
    }
}

@Composable
fun NuclearWarningBanner(nuclearTasks: List<Task>) {
    var isWarningActive by remember { mutableStateOf(true) }
    val infiniteTransition = rememberInfiniteTransition(label = "BlinkAlert")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Alpha"
    )

    if (isWarningActive && nuclearTasks.isNotEmpty()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .drawBehind {
                    drawRect(color = WarningRed.copy(alpha = alphaAnim * 0.12f))
                }
                .border(2.dp, WarningRed, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(14.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Nuclear",
                    tint = WarningRed,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "¡ALERTA NUCLEAR PENDIENTE!",
                        color = WarningRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Tareas bloqueando tu día: " + nuclearTasks.joinToString(", ") { it.title },
                        color = Charcoal,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { isWarningActive = false }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = SageGreen)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DashboardTab(
    viewModel: TaskViewModel,
    onEditTask: (Task) -> Unit
) {
    val tasks by viewModel.filteredTasks.collectAsState()
    val allTasksList by viewModel.allTasks.collectAsState()
    val logsList by viewModel.allLogs.collectAsState()
    val stats = remember(allTasksList, logsList) { viewModel.computeStats(allTasksList, logsList) }

    val query by viewModel.searchQuery.collectAsState()
    val selectedPriority by viewModel.filterPriority.collectAsState()
    val selectedStatus by viewModel.filterStatus.collectAsState()
    val selectedSort by viewModel.sortBy.collectAsState()

    var activePostponeTask by remember { mutableStateOf<Task?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            DashboardHeader(stats = stats)
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { viewModel.searchQuery.value = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_field"),
                        placeholder = { Text("Buscar tareas...", color = SageGreen) },
                        leadingIcon = { Icon(Icons.Filled.Search, "Search", tint = SageGreen) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                                    Icon(Icons.Filled.Close, "Clear", tint = SageGreen)
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Terracotta,
                            unfocusedBorderColor = StoneGray,
                            focusedContainerColor = CreamBg,
                            unfocusedContainerColor = CreamBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterBadge(
                            label = "Todos",
                            isSelected = selectedPriority == null,
                            onClick = { viewModel.filterPriority.value = null }
                        )
                        FilterBadge(
                            label = "Alta 🔥",
                            isSelected = selectedPriority == "HIGH",
                            onClick = { viewModel.filterPriority.value = "HIGH" }
                        )
                        FilterBadge(
                            label = "Media",
                            isSelected = selectedPriority == "MEDIUM",
                            onClick = { viewModel.filterPriority.value = "MEDIUM" }
                        )
                        FilterBadge(
                            label = "Baja",
                            isSelected = selectedPriority == "LOW",
                            onClick = { viewModel.filterPriority.value = "LOW" }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StoneGray.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Pendiente",
                                modifier = Modifier
                                    .clickable { viewModel.filterStatus.value = "PENDING" }
                                    .background(if (selectedStatus == "PENDING") Terracotta else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("filter_pending"),
                                color = if (selectedStatus == "PENDING") Color.White else Charcoal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Completada",
                                modifier = Modifier
                                    .clickable { viewModel.filterStatus.value = "COMPLETED" }
                                    .background(if (selectedStatus == "COMPLETED") Terracotta else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("filter_completed"),
                                color = if (selectedStatus == "COMPLETED") Color.White else Charcoal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        var showSortMenu by remember { mutableStateOf(false) }
                        Box {
                            TextButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("sort_selector_button")
                            ) {
                                Icon(Icons.Filled.Sort, "Sort", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Orden: " + when (selectedSort) {
                                        "DATE_DESC" -> "Fecha desc"
                                        "DATE_ASC" -> "Fecha asc"
                                        "DUE_DATE" -> "Vencimiento"
                                        "PRIORITY" -> "Prioridad"
                                        "INSISTENCE" -> "Insistencia"
                                        else -> "Por fecha"
                                    },
                                    fontSize = 12.sp,
                                    color = Terracotta,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Fecha creación (reciente)") },
                                    onClick = { viewModel.sortBy.value = "DATE_DESC"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Fecha creación (antiguo)") },
                                    onClick = { viewModel.sortBy.value = "DATE_ASC"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Fecha límite") },
                                    onClick = { viewModel.sortBy.value = "DUE_DATE"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Orden por Prioridad") },
                                    onClick = { viewModel.sortBy.value = "PRIORITY"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Orden por Insistencia") },
                                    onClick = { viewModel.sortBy.value = "INSISTENCE"; showSortMenu = false }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Lista de Tareas (" + tasks.size + ")",
                color = Charcoal,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
            )
        }

        if (tasks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Inbox,
                            contentDescription = "Empty",
                            tint = SageGreen,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No se encontraron tareas",
                            color = Charcoal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "¡Disfruta tu tiempo libre o agrega una nueva tarea pendiente!",
                            color = SageGreen,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }

        items(tasks, key = { it.id }) { task ->
            TaskCard(
                task = task,
                onCompleteToggle = { viewModel.toggleTaskComplete(task) },
                onPostponeClick = { activePostponeTask = task },
                onEditClick = { onEditTask(task) },
                onDeleteClick = { viewModel.deleteTask(task) }
            )
        }
    }

    if (activePostponeTask != null) {
        PostponeTaskDialog(
            task = activePostponeTask!!,
            onDismiss = { activePostponeTask = null },
            onPostpone = { minutes ->
                viewModel.postponeTask(activePostponeTask!!, minutes)
                activePostponeTask = null
            }
        )
    }
}

@Composable
fun DashboardHeader(stats: TaskStats) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "¡A Trabajar!",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Charcoal
                    )
                    Text(
                        text = "Vence a la postergación HOY.",
                        fontSize = 13.sp,
                        color = SageGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StoneGray.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = Terracotta,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "${stats.productivityStreak} d racha",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = Terracotta
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val progressPercent = if (stats.completedCount + stats.pendingCount > 0) {
                (stats.completedCount * 100) / (stats.completedCount + stats.pendingCount)
            } else {
                0
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progreso Diario de Tareas",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Charcoal
                )
                Text(
                    text = "$progressPercent%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Terracotta
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Terracotta,
                trackColor = StoneGray
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pendientes: ${stats.pendingCount}",
                    fontSize = 12.sp,
                    color = SageGreen,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Terminadas: ${stats.completedCount}",
                    fontSize = 12.sp,
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun FilterBadge(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) Terracotta else StoneGray.copy(alpha = 0.4f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else Charcoal
        )
    }
}

@Composable
fun TaskCard(
    task: Task,
    onCompleteToggle: () -> Unit,
    onPostponeClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val insistColor = when (task.insistence) {
        "NUCLEAR" -> WarningRed
        "INTENSO" -> Terracotta
        "NORMAL" -> SoftPeach
        else -> SuccessGreen
    }

    val prioLabel = when (task.priority) {
        "HIGH" -> "Alta 🔥"
        "MEDIUM" -> "Media"
        else -> "Baja"
    }

    val isPending = task.status == "PENDING"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = task.status == "COMPLETED",
                    onCheckedChange = { onCompleteToggle() },
                    colors = CheckboxDefaults.colors(checkedColor = SuccessGreen, uncheckedColor = SageGreen),
                    modifier = Modifier.testTag("task_check_${task.id}")
                )
                
                Spacer(modifier = Modifier.width(6.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Charcoal,
                            modifier = Modifier.testTag("task_title_${task.id}")
                        )

                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(insistColor)
                        )
                    }

                    if (task.description.isNotEmpty()) {
                        Text(
                            text = task.description,
                            color = SageGreen,
                            fontSize = 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Prioridad: $prioLabel",
                            fontSize = 11.sp,
                            color = if (task.priority == "HIGH") Terracotta else Charcoal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StoneGray.copy(alpha = 0.5f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )

                        Text(
                            text = "Insistencia: " + task.insistence,
                            fontSize = 11.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(insistColor)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )

                        if (task.postponedCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(WarningRed.copy(alpha = 0.1f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Schedule, "Postpone", tint = WarningRed, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "Pospuesta ${task.postponedCount}",
                                    fontSize = 11.sp,
                                    color = WarningRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (task.ignoredCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(WarningRed.copy(alpha = 0.1f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Snooze, "Ignored", tint = WarningRed, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "Ignorada ${task.ignoredCount}",
                                    fontSize = 11.sp,
                                    color = WarningRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (task.dueDate != null) {
                    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                    val diff = task.dueDate - System.currentTimeMillis()
                    val isOverdue = diff < 0 && isPending
                    val dueDateLabel = sdf.format(Date(task.dueDate))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Event,
                            contentDescription = "Fecha límite",
                            tint = if (isOverdue) WarningRed else SageGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = (if (isOverdue) "¡VENCIDA! " else "Vence: ") + dueDateLabel,
                            fontSize = 12.sp,
                            color = if (isOverdue) WarningRed else SageGreen,
                            fontWeight = if (isOverdue) FontWeight.Black else FontWeight.Bold
                        )
                    }
                } else {
                    Text("Sin fecha límite", fontSize = 11.sp, color = SageGreen)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (isPending) {
                        IconButton(
                            onClick = { onPostponeClick() },
                            modifier = Modifier.size(32.dp).testTag("task_postpone_${task.id}")
                        ) {
                            Icon(Icons.Filled.Snooze, "Posponer", tint = Terracotta)
                        }
                    }
                    IconButton(
                        onClick = { onEditClick() },
                        modifier = Modifier.size(32.dp).testTag("task_edit_${task.id}")
                    ) {
                        Icon(Icons.Filled.Edit, "Editar", tint = SageGreen)
                    }
                    IconButton(
                        onClick = { onDeleteClick() },
                        modifier = Modifier.size(32.dp).testTag("task_delete_${task.id}")
                    ) {
                        Icon(Icons.Filled.Delete, "Eliminar", tint = WarningRed)
                    }
                }
            }
        }
    }
}

@Composable
fun StatsTab(stats: TaskStats, logs: List<ActivityLog>) {
    var statsTimeSpan by remember { mutableStateOf("daily") } // "daily", "weekly", "monthly"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stats_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Tu Muro de Productividad",
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = Charcoal,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Racha de Alerta", fontSize = 13.sp, color = SageGreen, fontWeight = FontWeight.Bold)
                            Text("${stats.productivityStreak} Días Consecutivos", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Terracotta)
                        }
                        Icon(Icons.Filled.LocalFireDepartment, "Streak", tint = Terracotta, modifier = Modifier.size(40.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val formattedSeconds = stats.averageCompletionMillis / 1000
                    val formattedMinutes = formattedSeconds / 60
                    val timeString = if (formattedMinutes < 60) {
                        "$formattedMinutes minutos"
                    } else {
                        "${formattedMinutes / 60} horas ${formattedMinutes % 60} min"
                    }

                    Text("Tiempo Promedio de Cierre", fontSize = 12.sp, color = SageGreen, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (stats.completedCount > 0) timeString else "Sin resolver tareas",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Charcoal
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatSmallCard(
                    title = "Completadas",
                    value = stats.completedCount.toString(),
                    color = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                StatSmallCard(
                    title = "Pendientes",
                    value = stats.pendingCount.toString(),
                    color = SoftPeach,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatSmallCard(
                    title = "Aplazamiento",
                    value = "${stats.totalPostponed} veces",
                    color = Terracotta,
                    modifier = Modifier.weight(1f)
                )
                StatSmallCard(
                    title = "Ruidos Ignorados",
                    value = "${stats.totalIgnored} alertas",
                    color = WarningRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.SentimentDissatisfied, "Ignored task", tint = WarningRed, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("La más Procrastinada (Ignorada)", fontSize = 11.sp, color = SageGreen, fontWeight = FontWeight.Bold)
                        Text(
                            text = stats.highlyIgnoredTask,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Charcoal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tendencia de Completado",
                        color = Charcoal,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StoneGray.copy(alpha = 0.5f))
                    ) {
                        listOf("daily" to "Día", "weekly" to "Sem", "monthly" to "Mes").forEach { (span, name) ->
                            Text(
                                text = name,
                                modifier = Modifier
                                    .clickable { statsTimeSpan = span }
                                    .background(if (statsTimeSpan == span) Terracotta else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                color = if (statsTimeSpan == span) Color.White else Charcoal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val chartPoints = when (statsTimeSpan) {
                    "daily" -> stats.dailyCompletionCounts
                    "weekly" -> stats.weeklyCompletionCounts
                    else -> stats.monthlyCompletionCounts
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    CustomProductivityCanvas(dataPoints = chartPoints)
                }
            }
        }

        item {
            Text(
                text = "Historial de Alertas (" + logs.size + ")",
                color = Charcoal,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    text = "Aún no se registran actividades.",
                    fontSize = 13.sp,
                    color = SageGreen,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        items(logs.take(20)) { log ->
            LogFeedItem(log = log)
        }
    }
}

@Composable
fun StatSmallCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, fontSize = 12.sp, color = SageGreen, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Black, color = color)
        }
    }
}

@Composable
fun CustomProductivityCanvas(dataPoints: List<Pair<String, Int>>) {
    val labels = dataPoints.map { it.first }
    val values = dataPoints.map { it.second }
    val maxValue = remember(values) { (values.maxOrNull() ?: 1).coerceAtLeast(1) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        val leftPadding = 30f
        val bottomPadding = 40f
        val chartWidth = width - leftPadding - 10f
        val chartHeight = height - bottomPadding - 10f

        val gridLinesCount = 3
        for (i in 0..gridLinesCount) {
            val y = chartHeight - (chartHeight / gridLinesCount) * i + 10f
            drawLine(
                color = StoneGray,
                start = Offset(leftPadding, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )
        }

        val pointsCount = dataPoints.size
        val stepX = if (pointsCount > 1) chartWidth / (pointsCount - 1) else chartWidth

        val path = Path()
        val fillPath = Path()

        for (i in 0 until pointsCount) {
            val ratio = values[i].toFloat() / maxValue
            val xPos = leftPadding + (stepX * i)
            val yPos = chartHeight - (ratio * chartHeight) + 10f

            if (i == 0) {
                path.moveTo(xPos, yPos)
                fillPath.moveTo(xPos, chartHeight + 10f)
                fillPath.lineTo(xPos, yPos)
            } else {
                path.lineTo(xPos, yPos)
                fillPath.lineTo(xPos, yPos)
            }

            if (i == pointsCount - 1) {
                fillPath.lineTo(xPos, chartHeight + 10f)
                fillPath.close()
            }
        }

        if (dataPoints.isNotEmpty()) {
            drawPath(
                path = fillPath,
                color = Terracotta.copy(alpha = 0.08f)
            )
            drawPath(
                path = path,
                color = Terracotta,
                style = Stroke(width = 4f)
            )

            for (i in 0 until pointsCount) {
                val ratio = values[i].toFloat() / maxValue
                val xPos = leftPadding + (stepX * i)
                val yPos = chartHeight - (ratio * chartHeight) + 10f

                drawCircle(
                    color = Terracotta,
                    radius = 8f,
                    center = Offset(xPos, yPos)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4f,
                    center = Offset(xPos, yPos)
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        labels.forEach { label ->
            Text(
                text = label,
                fontSize = 10.sp,
                color = SageGreen,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(36.dp)
            )
        }
    }
}

@Composable
fun LogFeedItem(log: ActivityLog) {
    val icon = when (log.action) {
        "CREATED" -> Icons.Filled.AddCircle
        "COMPLETED" -> Icons.Filled.CheckCircle
        "POSTPONED" -> Icons.Filled.Snooze
        "DELETED" -> Icons.Filled.Delete
        else -> Icons.Filled.NotificationsActive
    }

    val iconColor = when (log.action) {
        "CREATED" -> Terracotta
        "COMPLETED" -> SuccessGreen
        "POSTPONED" -> SoftPeach
        "DELETED" -> WarningRed
        else -> WarningRed
    }

    val actionText = when (log.action) {
        "CREATED" -> "Tarea Creada"
        "COMPLETED" -> "Tarea Completada"
        "POSTPONED" -> "Postergada"
        "DELETED" -> "Eliminada"
        else -> "Alerta Disparada ✔"
    }

    val sdf = SimpleDateFormat("dd/MM, hh:mm a", Locale.getDefault())
    val dateString = sdf.format(Date(log.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = log.action, tint = iconColor, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = log.taskTitle, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Charcoal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = dateString, fontSize = 10.sp, color = SageGreen, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "$actionText: ${log.details}",
                    color = SageGreen,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SettingsTab(viewModel: TaskViewModel) {
    val themeDark by viewModel.themeDark.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val vibrationEnabled by viewModel.vibrationEnabled.collectAsState()
    val soundEnabled by viewModel.soundEnabled.collectAsState()
    val frequencyPreset by viewModel.frequencyPreset.collectAsState()

    var showBackupDialog by remember { mutableStateOf(false) }
    var backupString by remember { mutableStateOf("") }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = "Configuración e Insistencia",
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = Charcoal,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        item {
            SettingsCategoryTitle("Aparición Visual")
            SettingsToggleRow(
                title = "Tema Oscuro",
                description = "Forzar la visualización en color carbón premium para la noche.",
                checked = themeDark,
                onCheckedChange = { viewModel.setThemeDark(it) },
                tag = "setting_dark_theme"
            )
        }

        item {
            SettingsCategoryTitle("Mecanismo de insitencia")
            SettingsToggleRow(
                title = "Avisos de Alerta",
                description = "Dispara alertas agresivas para alejarte de aplazamientos.",
                checked = notificationsEnabled,
                onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                tag = "setting_notifications"
            )
            SettingsToggleRow(
                title = "Estremecimiento (Vibración)",
                description = "Vibración física intermitente según la importancia.",
                checked = vibrationEnabled,
                onCheckedChange = { viewModel.setVibrationEnabled(it) },
                tag = "setting_vibration"
            )
            SettingsToggleRow(
                title = "Alarmas Sonoras",
                description = "Reproduce ruidos y sonidos continuos de alta fidelidad.",
                checked = soundEnabled,
                onCheckedChange = { viewModel.setSoundEnabled(it) },
                tag = "setting_sound"
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Frecuencia de Alerta Nuclear", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Charcoal)
                    Text("Ajusta el nivel predeterminado para las alarmas nucleares.", fontSize = 12.sp, color = SageGreen)
                    
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(StoneGray.copy(alpha = 0.5f))
                    ) {
                        listOf("ESTÁNDAR" to "Estándar (1m)", "RÁPIDO" to "Rápido (30s)", "INSTANTTE" to "Crítico (15s)").forEach { (pKey, lbl) ->
                            val isSelected = frequencyPreset == pKey
                            Text(
                                text = lbl,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setFrequencyPreset(pKey) }
                                    .background(if (isSelected) Terracotta else Color.Transparent)
                                    .padding(vertical = 8.dp),
                                color = if (isSelected) Color.White else Charcoal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsCategoryTitle("Respaldo de Datos")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Célula de Almacenamiento", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Charcoal)
                    Text("Descarga un archivo portable con tus tareas e historial.", fontSize = 12.sp, color = SageGreen)
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.exportBackup()
                                ToastHelper.show(context, "¡Copia de seguridad en portapapeles y lista para compartir!")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                            modifier = Modifier.weight(1f).testTag("backup_export")
                        ) {
                            Icon(Icons.Filled.Share, "Export", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                backupString = ""
                                showBackupDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Charcoal),
                            modifier = Modifier.weight(1f).testTag("backup_import")
                        ) {
                            Icon(Icons.Filled.CloudUpload, "Import", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            SettingsCategoryTitle("Mantenimiento Agresivo")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Button(
                        onClick = {
                            viewModel.clearStatsOnly()
                            ToastHelper.show(context, "Historial de estadísticas reiniciado.")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarningRed.copy(alpha = 0.1f), contentColor = WarningRed),
                        modifier = Modifier.fillMaxWidth().testTag("reset_stats_button")
                    ) {
                        Icon(Icons.Filled.SettingsBackupRestore, "Rest", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reiniciar Estadísticas", fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            viewModel.clearAllData()
                            ToastHelper.show(context, "Todas las tareas e historial destruidos.")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarningRed),
                        modifier = Modifier.fillMaxWidth().testTag("reset_all_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, "Sweep", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Borrar Todo (Formatear)", fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showBackupDialog) {
        Dialog(onDismissRequest = { showBackupDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Importar Copia Seguridad", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Charcoal)
                    Text("Pega el texto de respaldo exportado anteriormente:", fontSize = 12.sp, color = SageGreen, modifier = Modifier.padding(vertical = 4.dp))
                    
                    OutlinedTextField(
                        value = backupString,
                        onValueChange = { backupString = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .testTag("backup_import_input"),
                        placeholder = { Text("Pega el JSON aquí...", fontSize = 12.sp, color = SageGreen) },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Terracotta, unfocusedBorderColor = StoneGray)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showBackupDialog = false }) {
                            Text("Cancelar", color = SageGreen)
                        }
                        Button(
                            onClick = {
                                val ok = viewModel.importBackup(backupString)
                                if (ok) {
                                    ToastHelper.show(context, "¡Copia de seguridad cargada con éxito!")
                                    showBackupDialog = false
                                } else {
                                    ToastHelper.show(context, "Código de seguridad no válido.")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                            modifier = Modifier.testTag("backup_import_submit")
                        ) {
                            Text("Restaurar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsCategoryTitle(text: String) {
    Text(
        text = text,
        color = SageGreen,
        fontSize = 12.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
        letterSpacing = 1.sp
    )
}

@Composable
fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Charcoal)
                Text(text = description, fontSize = 11.sp, color = SageGreen, modifier = Modifier.padding(end = 6.dp))
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Terracotta),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
fun CreateOrEditTaskDialog(
    taskToEdit: Task? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, priority: String, insistence: String, dueDate: Long?) -> Unit
) {
    var title by remember { mutableStateOf(taskToEdit?.title ?: "") }
    var description by remember { mutableStateOf(taskToEdit?.description ?: "") }
    var priority by remember { mutableStateOf(taskToEdit?.priority ?: "MEDIUM") }
    var insistence by remember { mutableStateOf(taskToEdit?.insistence ?: "NORMAL") }
    
    var selectedDeadlineOffsetMinutes by remember { mutableStateOf<Long?>(taskToEdit?.let { 0L } ?: null) }

    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("task_form_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (taskToEdit == null) "Crear Nueva Tarea" else "Editar Tarea",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Charcoal,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Text("Título", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SageGreen)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("E.g. Beber agua / Pagar deudas...", color = SageGreen.copy(alpha = 0.6f)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("task_form_title"),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Terracotta, unfocusedBorderColor = StoneGray),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text("Detalles / Descripción", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SageGreen)
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = { Text("Escribe detalles para recordarte...", color = SageGreen.copy(alpha = 0.6f)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .height(80.dp)
                        .testTag("task_form_desc"),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Terracotta, unfocusedBorderColor = StoneGray),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text("Prioridad", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SageGreen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StoneGray.copy(alpha = 0.5f))
                ) {
                    listOf("LOW" to "Baja", "MEDIUM" to "Media", "HIGH" to "Alta").forEach { (key, lbl) ->
                        val isSelected = priority == key
                        Text(
                            text = lbl,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { priority = key }
                                .background(if (isSelected) Terracotta else Color.Transparent)
                                .padding(vertical = 8.dp)
                                .testTag("task_prio_select_$key"),
                            color = if (isSelected) Color.White else Charcoal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text("Nivel de Insistencia (Recordatorios)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SageGreen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StoneGray.copy(alpha = 0.5f))
                ) {
                    listOf("SUAVE" to "Suave", "NORMAL" to "Normal", "INTENSO" to "Intenso", "NUCLEAR" to "Nuclear").forEach { (key, lbl) ->
                        val isSelected = insistence == key
                        Text(
                            text = lbl,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { insistence = key }
                                .background(if (isSelected) Terracotta else Color.Transparent)
                                .padding(vertical = 8.dp)
                                .testTag("task_insist_select_$key"),
                            color = if (isSelected) Color.White else Charcoal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Fecha Límite Próxima", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SageGreen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StoneGray.copy(alpha = 0.5f))
                ) {
                    listOf(
                        null to "Sin tope",
                        15L to "15 min",
                        60L to "1 hora",
                        240L to "4 horas",
                        1440L to "1 día"
                    ).forEach { (offset, lbl) ->
                        val isSelected = selectedDeadlineOffsetMinutes == offset
                        Text(
                            text = lbl,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedDeadlineOffsetMinutes = offset }
                                .background(if (isSelected) Terracotta else Color.Transparent)
                                .padding(vertical = 8.dp)
                                .testTag("task_due_select_${offset ?: "none"}"),
                            color = if (isSelected) Color.White else Charcoal,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onDismiss() }) {
                        Text("Cancelar", color = SageGreen, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(
                        onClick = {
                            if (title.trim().isNotEmpty()) {
                                val computedDue = selectedDeadlineOffsetMinutes?.let {
                                    System.currentTimeMillis() + (it * 60 * 1000)
                                } ?: taskToEdit?.dueDate
                                onSave(title, description, priority, insistence, computedDue)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        modifier = Modifier.testTag("task_form_submit"),
                        enabled = title.trim().isNotEmpty()
                    ) {
                        Text(text = if (taskToEdit == null) "Guardar" else "Confirmar")
                    }
                }
            }
        }
    }
}

@Composable
fun PostponeTaskDialog(
    task: Task,
    onDismiss: () -> Unit,
    onPostpone: (minutes: Long) -> Unit
) {
    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "¿Ya? - Aplazar tarea",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Charcoal
                )
                Text(
                    text = "Selecciona cuánto tiempo ganar para \"${task.title}\":",
                    fontSize = 13.sp,
                    color = SageGreen,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                val options = listOf(
                    5L to "5 minutos",
                    15L to "15 minutos",
                    60L to "1 hora",
                    180L to "3 horas",
                    1440L to "1 día"
                )

                options.forEach { (mins, lbl) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StoneGray.copy(alpha = 0.3f))
                            .clickable { onPostpone(mins) }
                            .padding(12.dp)
                            .testTag("postpone_option_$mins"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = lbl, fontWeight = FontWeight.Bold, color = Terracotta, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = { onDismiss() },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cancelar", color = SageGreen)
                }
            }
        }
    }
}

object ToastHelper {
    fun show(context: Context, text: String) {
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    }
}
