package com.rider.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rider.app.core.model.GroupTaggedPoll
import com.rider.app.core.model.GroupTaggedTour
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TourPoll
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SessionViewModel(val repository: RiderRepository) : ViewModel() {
  val isSessionReady: StateFlow<Boolean> = repository.isSessionReady
  val currentUser: StateFlow<RiderUser?> = repository.currentUser
  val activeGroup: StateFlow<RiderGroup?> = repository.activeGroup
  val savedDestination: StateFlow<String> = repository.savedDestination

  fun saveDestination(name: String) = repository.saveLastDestination(name)
  fun signOut() = repository.signOut()
}

class DashboardViewModel(val repository: RiderRepository) : ViewModel() {
  val currentUser: StateFlow<RiderUser?> = repository.currentUser
  val activeGroup: StateFlow<RiderGroup?> = repository.activeGroup
  val taggedGroups: StateFlow<List<RiderGroup>> = repository.taggedGroups
  val taggedGroupTours: StateFlow<List<GroupTaggedTour>> = repository.taggedGroupTours
}

class ToursViewModel(val repository: RiderRepository) : ViewModel() {
  val tours: StateFlow<List<Tour>> = repository.tours
  val currentUser: StateFlow<RiderUser?> = repository.currentUser
  val activeGroup: StateFlow<RiderGroup?> = repository.activeGroup
}

enum class PeopleFilter {
  ALL,
  PENDING,
  ADMINS,
  SUSPENDED,
}

enum class PeopleSort(val label: String) {
  NAME_ASC("Name A–Z"),
  ROLE("Role"),
  STATUS("Status"),
}

class PeopleViewModel(val repository: RiderRepository) : ViewModel() {
  val users: StateFlow<List<RiderUser>> = repository.users
  val groups: StateFlow<List<RiderGroup>> = repository.groups
  val currentUser: StateFlow<RiderUser?> = repository.currentUser
  val activeGroup: StateFlow<RiderGroup?> = repository.activeGroup

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _statusFilter = MutableStateFlow(PeopleFilter.ALL)
  val statusFilter: StateFlow<PeopleFilter> = _statusFilter.asStateFlow()

  private val _sortOrder = MutableStateFlow(PeopleSort.NAME_ASC)
  val sortOrder: StateFlow<PeopleSort> = _sortOrder.asStateFlow()

  private val _selectedGroupFilterId = MutableStateFlow("")
  val selectedGroupFilterId: StateFlow<String> = _selectedGroupFilterId.asStateFlow()

  private val _selectedPendingIds = MutableStateFlow<Set<String>>(emptySet())
  val selectedPendingIds: StateFlow<Set<String>> = _selectedPendingIds.asStateFlow()

  fun setSearchQuery(query: String) { _searchQuery.value = query }
  fun setStatusFilter(filter: PeopleFilter) { _statusFilter.value = filter }
  fun setSortOrder(sort: PeopleSort) { _sortOrder.value = sort }
  fun setGroupFilter(groupId: String) { _selectedGroupFilterId.value = groupId }

  fun togglePendingSelection(userId: String) {
    val cur = _selectedPendingIds.value
    _selectedPendingIds.value = if (userId in cur) cur - userId else cur + userId
  }

  fun clearPendingSelection() { _selectedPendingIds.value = emptySet() }

  fun approveUser(user: RiderUser) {
    viewModelScope.launch {
      repository.updateUserStatusAndRole(user.id, RegistrationStatus.APPROVED, user.role)
    }
  }

  fun rejectUser(user: RiderUser, reason: String, decidedBy: String) {
    viewModelScope.launch {
      repository.updateUserDetails(
        user.copy(
          status = RegistrationStatus.REJECTED,
          decisionReason = reason.trim(),
          decidedBy = decidedBy,
        ),
      )
    }
  }

  fun bulkApproveSelected() {
    val ids = _selectedPendingIds.value
    _selectedPendingIds.value = emptySet()
    viewModelScope.launch {
      users.value.filter { it.id in ids }.forEach { u ->
        repository.updateUserStatusAndRole(u.id, RegistrationStatus.APPROVED, u.role)
      }
    }
  }

  fun changeRole(user: RiderUser, newRole: UserRole) {
    viewModelScope.launch {
      repository.updateUserStatusAndRole(user.id, user.status, newRole)
    }
  }

  fun suspendUser(user: RiderUser) {
    viewModelScope.launch {
      repository.updateUserStatusAndRole(user.id, RegistrationStatus.SUSPENDED, user.role)
    }
  }

  fun undoUserChange(previousSnapshot: RiderUser) {
    viewModelScope.launch {
      repository.updateUserDetails(previousSnapshot)
    }
  }
}

enum class RegistrationRoleOption(val label: String, val userRole: UserRole, val isSuperAdmin: Boolean) {
  MEMBER("Member", UserRole.MEMBER, false),
  ADMIN("Admin", UserRole.ADMIN, false),
  SUPER_ADMIN("Super Admin", UserRole.ADMIN, true),
}

data class RegistrationFormState(
  val editingUserId: String? = null,
  val currentStep: Int = 1,
  val imageUrl: String = "",
  val name: String = "",
  val phone: String = "",
  val bikeReg: String = "",
  val roleOption: RegistrationRoleOption = RegistrationRoleOption.MEMBER,
  val username: String = "",
  val password: String = "",
  val isActive: Boolean = true,
  val selectedGroupId: String = "",
  val imageUrlError: String? = null,
  val nameError: String? = null,
  val phoneError: String? = null,
  val usernameError: String? = null,
  val passwordError: String? = null,
  val submitError: String? = null,
  val isSubmitting: Boolean = false,
  val submittedUser: RiderUser? = null,
)

class RegistrationViewModel(val repository: RiderRepository) : ViewModel() {
  val groups: StateFlow<List<RiderGroup>> = repository.groups
  val users: StateFlow<List<RiderUser>> = repository.users
  val currentUser: StateFlow<RiderUser?> = repository.currentUser

  private val _state = MutableStateFlow(RegistrationFormState())
  val state: StateFlow<RegistrationFormState> = _state.asStateFlow()

  fun initForMode(editingUser: RiderUser?, defaultGroupId: String?) {
    if (editingUser != null) {
      if (_state.value.editingUserId != editingUser.id) {
        val roleOpt = when {
          editingUser.isSuperAdmin -> RegistrationRoleOption.SUPER_ADMIN
          editingUser.role == UserRole.ADMIN -> RegistrationRoleOption.ADMIN
          else -> RegistrationRoleOption.MEMBER
        }
        _state.value = RegistrationFormState(
          editingUserId = editingUser.id,
          imageUrl = editingUser.photoUrl,
          name = editingUser.name,
          phone = editingUser.phone,
          bikeReg = editingUser.defaultBikeReg,
          roleOption = roleOpt,
          username = editingUser.username,
          password = editingUser.password,
          isActive = editingUser.status == RegistrationStatus.APPROVED,
          selectedGroupId = defaultGroupId ?: groups.value.firstOrNull()?.id.orEmpty(),
        )
      }
    } else if (_state.value.editingUserId != null || _state.value.submittedUser != null) {
      _state.value = RegistrationFormState(
        selectedGroupId = defaultGroupId ?: groups.value.firstOrNull()?.id.orEmpty(),
      )
    } else if (_state.value.selectedGroupId.isBlank()) {
      _state.value = _state.value.copy(
        selectedGroupId = defaultGroupId ?: groups.value.firstOrNull()?.id.orEmpty(),
      )
    }
  }

  fun update(transform: (RegistrationFormState) -> RegistrationFormState) {
    _state.value = transform(_state.value)
  }

  fun isValidHttpUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
      return false
    }
    return runCatching { java.net.URL(trimmed).host.isNotBlank() }.getOrDefault(false)
  }

  fun validateIndianPhone(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    val ten = if (digits.length > 10) digits.takeLast(10) else digits
    return if (ten.length != 10) "Enter a valid 10-digit phone number." else null
  }

  fun checkDuplicatePhone(raw: String, excludeUserId: String?): String? {
    val norm = repository.userAdminRepository.normalizePhone(raw)
    val dup = users.value.firstOrNull {
      it.id != excludeUserId && repository.userAdminRepository.normalizePhone(it.phone) == norm
    }
    return if (dup != null) "Phone number is already registered (${dup.name})." else null
  }

  fun validateForm(): Boolean {
    val s = _state.value
    val isEdit = s.editingUserId != null
    val urlErr = if (s.imageUrl.isNotBlank() && !isValidHttpUrl(s.imageUrl)) {
      "Enter a valid http:// or https:// image URL."
    } else null
    val nErr = if (s.name.trim().isBlank()) "Full Name is required." else null
    val pErr = if (isEdit && s.phone.trim() in setOf("123", "0000")) null else {
      validateIndianPhone(s.phone) ?: checkDuplicatePhone(s.phone, s.editingUserId)
    }
    val uTrim = s.username.trim()
    val uErr = when {
      !isEdit && uTrim.isBlank() -> "Login Username is required."
      uTrim.any { it.isWhitespace() } -> "Username cannot contain spaces."
      uTrim.isNotBlank() && users.value.any {
        it.id != s.editingUserId && it.username.equals(uTrim, ignoreCase = true)
      } -> "Username '@$uTrim' is already taken."
      else -> null
    }
    val passErr = if (!isEdit && s.password.isBlank()) "Password is required." else null

    _state.value = s.copy(
      imageUrlError = urlErr,
      nameError = nErr,
      phoneError = pErr,
      usernameError = uErr,
      passwordError = passErr,
      submitError = null,
    )
    return urlErr == null && nErr == null && pErr == null && uErr == null && passErr == null
  }

  fun submit(editingUser: RiderUser?, onSuccess: (RiderUser) -> Unit) {
    if (!validateForm()) return
    val s = _state.value
    val canAssignSuperAdmin = currentUser.value?.isSuperAdmin == true
    val effectiveRoleOption = if (s.roleOption == RegistrationRoleOption.SUPER_ADMIN && !canAssignSuperAdmin) {
      if (editingUser?.isSuperAdmin == true) RegistrationRoleOption.SUPER_ADMIN else RegistrationRoleOption.MEMBER
    } else s.roleOption

    _state.value = s.copy(isSubmitting = true, submitError = null)
    val resolvedGroupId = s.selectedGroupId.takeIf { it.isNotBlank() } ?: repository.activeGroup.value?.id

    viewModelScope.launch {
      if (editingUser != null) {
        val nextStatus = if (s.isActive) RegistrationStatus.APPROVED else RegistrationStatus.SUSPENDED
        val updatedUser = editingUser.copy(
          name = s.name.trim(),
          phone = s.phone.trim(),
          username = s.username.trim(),
          password = s.password.trim().ifBlank { editingUser.password },
          photoUrl = s.imageUrl.trim(),
          defaultBikeReg = s.bikeReg.trim().uppercase(),
          role = effectiveRoleOption.userRole,
          isSuperAdmin = effectiveRoleOption.isSuperAdmin,
          status = nextStatus,
        )
        repository.updateUserDetails(updatedUser)
          .onSuccess {
            repository.updateUserStatusAndRole(updatedUser.id, nextStatus, effectiveRoleOption.userRole)
            _state.value = _state.value.copy(isSubmitting = false, submittedUser = updatedUser)
            onSuccess(updatedUser)
          }
          .onFailure { err ->
            _state.value = _state.value.copy(
              isSubmitting = false,
              submitError = err.message ?: "Unable to update member.",
            )
          }
      } else {
        repository.registerUser(
          name = s.name,
          email = "",
          phone = s.phone,
          homeCity = repository.activeGroup.value?.defaultLocation ?: "Kolkata",
          bikeModel = "",
          bikeReg = s.bikeReg,
          username = s.username,
          password = s.password,
          photoUrl = s.imageUrl,
          role = effectiveRoleOption.userRole,
          isSuperAdmin = effectiveRoleOption.isSuperAdmin,
          initialStatus = if (s.isActive) RegistrationStatus.APPROVED else RegistrationStatus.SUSPENDED,
          groupId = resolvedGroupId,
        ).onSuccess { created ->
          _state.value = _state.value.copy(
            isSubmitting = false,
            submittedUser = created,
          )
          onSuccess(created)
        }.onFailure { err ->
          _state.value = _state.value.copy(
            isSubmitting = false,
            submitError = err.message ?: "Unable to register member.",
          )
        }
      }
    }
  }
}

class RiderViewModelFactory(private val repository: RiderRepository) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return when {
      modelClass.isAssignableFrom(SessionViewModel::class.java) -> SessionViewModel(repository) as T
      modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(repository) as T
      modelClass.isAssignableFrom(ToursViewModel::class.java) -> ToursViewModel(repository) as T
      modelClass.isAssignableFrom(PeopleViewModel::class.java) -> PeopleViewModel(repository) as T
      modelClass.isAssignableFrom(RegistrationViewModel::class.java) -> RegistrationViewModel(repository) as T
      else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
