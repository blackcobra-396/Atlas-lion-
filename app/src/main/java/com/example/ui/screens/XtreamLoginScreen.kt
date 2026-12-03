package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.XtreamAccountInfo
import com.example.model.XtreamCredentials
import com.example.ui.components.GoldenButton
import com.example.ui.theme.*

@Composable
fun XtreamLoginScreen(
    savedCredentials: XtreamCredentials?,
    cachedAccountInfo: XtreamAccountInfo?,
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: (XtreamCredentials) -> Unit,
    onEnterCatalog: () -> Unit,
    onClearSaved: () -> Unit
) {
    var serverUrl by remember { mutableStateOf(savedCredentials?.serverUrl ?: "") }
    var username by remember { mutableStateOf(savedCredentials?.username ?: "") }
    var password by remember { mutableStateOf(savedCredentials?.password ?: "") }
    var rememberMe by remember { mutableStateOf(savedCredentials?.rememberMe ?: true) }
    var passwordVisible by remember { mutableStateOf(false) }
    var showEditForm by remember { mutableStateOf(savedCredentials == null) }

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Brand Lion Emblem & Title
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AtlasCardSurface)
                    .border(1.5.dp, AtlasGold, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_atlas_lion_logo),
                    contentDescription = "ATLAS LION Logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ATLAS LION",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    color = AtlasGold
                )
                Text(
                    text = "XTREAM CODES IPTV PLAYER",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = AtlasTextSecondary
                )
            }

            // Quick Resume Card (if credentials are saved and user hasn't toggled edit form)
            if (savedCredentials != null && cachedAccountInfo != null && !showEditForm) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, AtlasGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AtlasSuccessGreen)
                                )
                                Text(
                                    text = "Abonnement Actif / Active Account",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AtlasSuccessGreen
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AtlasVioletDark,
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasViolet)
                            ) {
                                Text(
                                    text = cachedAccountInfo.status.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AtlasGoldLight,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = AtlasSurfaceBorder, thickness = 0.8.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Utilisateur / User: ${cachedAccountInfo.username}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = AtlasTextPrimary
                            )
                            Text(
                                text = "Serveur: ${cachedAccountInfo.serverUrl}",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary
                            )
                            Text(
                                text = "Expiration: ${cachedAccountInfo.expDateFormatted}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AtlasGold
                            )
                            Text(
                                text = "Lectures simultanées: Max ${cachedAccountInfo.maxConnections} écran(s)",
                                fontSize = 11.sp,
                                color = AtlasTextMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        GoldenButton(
                            text = "Accéder au Streaming / Stream Now",
                            icon = Icons.Default.PlayArrow,
                            onClick = onEnterCatalog,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = { showEditForm = true }) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = AtlasVioletLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Changer de compte", color = AtlasVioletLight, fontSize = 12.sp)
                            }

                            TextButton(onClick = onClearSaved) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = AtlasLiveRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Déconnexion", color = AtlasLiveRed, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                // Connection Form Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasSurfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Subtitle Instructions in FR / EN / AR
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Saisissez les 3 identifiants fournis par votre revendeur (Emega / Dino) :",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary
                            )
                            Text(
                                text = "Enter the 3 credentials provided by your IPTV reseller:",
                                fontSize = 11.sp,
                                color = AtlasTextMuted
                            )
                            Text(
                                text = "أدخل البيانات الثلاث المقدمة من الموزع الخاص بك:",
                                fontSize = 11.sp,
                                color = AtlasGold.copy(alpha = 0.8f),
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Field 1: Server URL / DNS
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("URL du Serveur / Server DNS") },
                            placeholder = { Text("http://example.com:8080") },
                            leadingIcon = {
                                Icon(Icons.Default.Dns, contentDescription = null, tint = AtlasGold)
                            },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AtlasGold,
                                unfocusedBorderColor = AtlasSurfaceBorder,
                                focusedTextColor = AtlasTextPrimary,
                                unfocusedTextColor = AtlasTextPrimary,
                                focusedLabelColor = AtlasGold,
                                unfocusedLabelColor = AtlasTextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xtream_server_url_input")
                        )

                        // Field 2: Username
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Identifiant / Username") },
                            placeholder = { Text("Nom d'utilisateur") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = AtlasGold)
                            },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AtlasGold,
                                unfocusedBorderColor = AtlasSurfaceBorder,
                                focusedTextColor = AtlasTextPrimary,
                                unfocusedTextColor = AtlasTextPrimary,
                                focusedLabelColor = AtlasGold,
                                unfocusedLabelColor = AtlasTextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xtream_username_input")
                        )

                        // Field 3: Password with Show/Hide toggle
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Mot de passe / Password") },
                            placeholder = { Text("••••••••") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = AtlasGold)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = AtlasTextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                                        onLogin(XtreamCredentials(serverUrl, username, password, rememberMe))
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AtlasGold,
                                unfocusedBorderColor = AtlasSurfaceBorder,
                                focusedTextColor = AtlasTextPrimary,
                                unfocusedTextColor = AtlasTextPrimary,
                                focusedLabelColor = AtlasGold,
                                unfocusedLabelColor = AtlasTextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xtream_password_input")
                        )

                        // Remember Me Switch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rememberMe = !rememberMe }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Mémoriser mes identifiants",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AtlasTextPrimary
                                )
                                Text(
                                    text = "Remember credentials on this device",
                                    fontSize = 11.sp,
                                    color = AtlasTextMuted
                                )
                            }
                            Switch(
                                checked = rememberMe,
                                onCheckedChange = { rememberMe = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AtlasGold,
                                    checkedTrackColor = AtlasVioletDark,
                                    uncheckedThumbColor = AtlasTextMuted,
                                    uncheckedTrackColor = AtlasCardSurface
                                )
                            )
                        }

                        // Multilingual Error Display Banner
                        if (errorMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AtlasLiveRed.copy(alpha = 0.15f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasLiveRed.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AtlasLiveRed, modifier = Modifier.size(20.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = errorMessage,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFF8585)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Submit Connect Button with TV Focus state
                        val interactionSource = remember { MutableInteractionSource() }
                        val isFocused by interactionSource.collectIsFocusedAsState()
                        val scale by animateFloatAsState(if (isFocused) 1.03f else 1.0f, label = "loginBtnScale")

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onLogin(XtreamCredentials(serverUrl, username, password, rememberMe))
                            },
                            enabled = !isLoading && serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .scale(scale)
                                .focusable(interactionSource = interactionSource)
                                .testTag("xtream_connect_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AtlasGold,
                                contentColor = AtlasBlack,
                                disabledContainerColor = AtlasCardSurface,
                                disabledContentColor = AtlasTextMuted
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = AtlasBlack,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Connexion au serveur...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("SE CONNECTER / SIGN IN", fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }

                        if (savedCredentials != null && showEditForm) {
                            TextButton(
                                onClick = { showEditForm = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Annuler / Revenir au compte sauvegardé", color = AtlasTextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Provider Note Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AtlasSurface,
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(15.dp))
                        Text("Gestion multi-écrans & connexions", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                    }
                    Text(
                        text = "Vous pouvez enregistrer vos identifiants sur tous vos appareils (Smartphone, Tablette, TV Box). Votre fournisseur autorise 1 lecture simultanée : veillez à fermer le flux sur un appareil avant d'en lancer un autre.",
                        fontSize = 11.sp,
                        color = AtlasTextSecondary,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}
