                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(3.dp)
                            .shadow(4.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold, Color.Transparent)))
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(13.dp)),
                        color = Color(0xFF092541),
                        shape = RoundedCornerShape(13.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(listOf(dashboardGold.copy(alpha = 0.78f), dashboardIce.copy(alpha = 0.62f), dashboardGold.copy(alpha = 0.42f)))
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(Color(0xFF1A527B), Color(0xFF0A2947), Color(0xFF12385C))))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                Modifier.size(38.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                    .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Event, contentDescription = null, tint = dashboardGold, modifier = Modifier.size(19.dp))
                            }
                            Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(dashboardGold, dashboardIce))))
                            Text(
                                dashboardText(currentLang, "Événements et préparation Coach", "Events and Coach preparation", "Events und Coach-Vorbereitung", "Etkinlikler ve Koç hazırlığı", "События и подготовка помощника", "活动与教练准备", "Eventi e preparazione Coach"),
                                modifier = Modifier.weight(1f).semantics { heading() }.testTag("dashboard-events-heading"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = dashboardGold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compactEventCards = maxWidth < 390.dp
                    listOf(
                        Triple(AdviceMode.GORILLA_LEGION, "🦍", dashboardText(currentLang, "Gorille", "Gorilla", "Gorilla", "Goril", "Горилла", "大猩猩", "Gorilla")),
                        Triple(AdviceMode.TRIAL_CAGE, "🏆", dashboardText(currentLang, "Cage", "Cage", "Käfig", "Kafes", "Клетка", "牢笼", "Gabbia")),
                        Triple(AdviceMode.TURMOIL_SURGE, "⚔️", dashboardText(currentLang, "Tumulte", "Turmoil", "Aufruhr", "Kargaşa", "Смятение", "动乱", "Tumulto"))
                    ).forEach { (mode, symbol, label) ->
                        val eventAccent = when (mode) {
                            AdviceMode.GORILLA_LEGION -> Color(0xFF73DFFF)
                            AdviceMode.TRIAL_CAGE -> Color(0xFFFFC857)
                            AdviceMode.TURMOIL_SURGE -> Color(0xFFFF987A)
                            else -> dashboardIce
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                                .shadow(6.dp, RoundedCornerShape(16.dp))
                                .clickable(onClick = { onOpenEventMode(mode) }, role = Role.Button),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF123D64)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 9.dp),
                            border = androidx.compose.foundation.BorderStroke(2.5.dp, Brush.horizontalGradient(listOf(Color(0xFFFFF0C4), eventAccent, dashboardGold, eventAccent)))
                        ) {