package com.example.juntavecinosapp.data.repository

import com.example.juntavecinosapp.data.model.UsuarioDto
import com.example.juntavecinosapp.data.model.RestablecerRequest
import com.example.juntavecinosapp.data.model.RecuperarRequest
import com.example.juntavecinosapp.data.model.ActualizarUsuarioRequest
import com.example.juntavecinosapp.data.local.UsuarioDao
import com.example.juntavecinosapp.data.model.LoginRequest
import com.example.juntavecinosapp.data.model.RegistroRequest
import com.example.juntavecinosapp.data.model.aUsuario
import com.example.juntavecinosapp.data.model.mensajeDeError
import com.example.juntavecinosapp.data.remote.RetrofitInstance
import com.example.juntavecinosapp.model.Usuario
import retrofit2.HttpException
import java.io.IOException

/** Punto de acceso a los datos de usuarios. Los ViewModels usan esta clase, no el DAO. */
class UsuarioRepository(private val usuarioDao: UsuarioDao) {

    /** Registra en ms-admin y guarda en Room con el id del servidor. Sin red: solo Room. */
    suspend fun registrar(usuario: Usuario): Long {
        return try {
            val remoto = RetrofitInstance.adminApi.registrar(
                RegistroRequest(usuario.nombre, usuario.correo, usuario.clave)
            )
            usuarioDao.insertar(remoto.aUsuario(usuario.clave))
        } catch (e: HttpException) {
            throw Exception(mensajeDeError(e))   // ej: correo ya registrado
        } catch (e: IOException) {
            usuarioDao.insertar(usuario)
        }
    }

    /** Login en ms-admin; si responde, se guarda en Room. Sin red: login local. */
    suspend fun iniciarSesion(correo: String, clave: String): Usuario? {
        return try {
            val remoto = RetrofitInstance.adminApi.login(LoginRequest(correo, clave))
            val usuario = remoto.aUsuario(clave)
            usuarioDao.insertar(usuario)
            usuario
        } catch (e: HttpException) {
            throw Exception(mensajeDeError(e))   // ej: credenciales incorrectas
        } catch (e: IOException) {
            usuarioDao.iniciarSesion(correo, clave)
        }
    }

    /** Sirve para saber si un correo ya está registrado. */
    suspend fun buscarPorCorreo(correo: String): Usuario? =
        usuarioDao.buscarPorCorreo(correo)

    suspend fun buscarPorId(id: Int): Usuario? = usuarioDao.buscarPorId(id)

    // ---------- Recuperar clave (siempre necesita el servidor) ----------

    /** Paso 1: ms-admin genera el código y lo envía al correo. */
    suspend fun solicitarCodigo(correo: String) = conServidor {
        RetrofitInstance.adminApi.solicitarCodigo(RecuperarRequest(correo))
    }

    /** Paso 2: cambia la clave con el código y actualiza también la copia de Room. */
    suspend fun restablecerClave(correo: String, codigo: String, clave: String) {
        conServidor {
            RetrofitInstance.adminApi.restablecerClave(RestablecerRequest(correo, codigo, clave))
        }
        usuarioDao.actualizarClave(correo, clave)
    }

    // ---------- Editar perfil ----------

    /** Guarda el nombre y el correo en ms-admin y actualiza la copia de Room. */
    suspend fun actualizarPerfil(usuario: Usuario, nombre: String, correo: String): Usuario {
        val remoto = conServidor {
            RetrofitInstance.adminApi.actualizarUsuario(
                usuario.id, ActualizarUsuarioRequest(nombre = nombre, email = correo)
            )
        }
        val actualizado = remoto.aUsuario(usuario.clave)
        usuarioDao.insertar(actualizado)
        return actualizado
    }

    // ---------- Gestión de usuarios (solo administrador) ----------

    suspend fun listarUsuarios(): List<UsuarioDto> = conServidor {
        RetrofitInstance.adminApi.listarUsuarios()
    }

    suspend fun cambiarRol(id: Int, rol: String): UsuarioDto = conServidor {
        RetrofitInstance.adminApi.actualizarUsuario(id, ActualizarUsuarioRequest(rol = rol))
    }

    suspend fun cambiarActivo(id: Int, activo: Boolean): UsuarioDto = conServidor {
        RetrofitInstance.adminApi.actualizarUsuario(id, ActualizarUsuarioRequest(activo = activo))
    }

    /** Ejecuta la llamada y transforma los errores en un mensaje para la pantalla. */
    private suspend fun <T> conServidor(llamada: suspend () -> T): T {
        return try {
            llamada()
        } catch (e: HttpException) {
            throw Exception(mensajeDeError(e))
        } catch (e: IOException) {
            throw Exception("No hay conexión con el servidor. Intenta de nuevo.")
        }
    }
}
