package net.bis5.worklogger.controller;


import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.transaction.Transactional;

import org.primefaces.PrimeFaces;

import io.quarkus.runtime.annotations.RegisterForReflection;
import net.bis5.worklogger.entity.WorkUser;

@Named
@RequestScoped
public class UserController {

    private final WorkUser user;
    private final HttpServletRequest request;

    @Inject
    public UserController(HttpServletRequest request) {
        this.request = request;
        user = WorkUser.findByUserName(request.getRemoteUser()).get();
    }

    public void changePassword() {
        PrimeFaces.current().dialog().openDynamic("changePassword");
    }

    private ChangePassword changePassword = new ChangePassword();

    public ChangePassword getChangePassword() {
        return changePassword;
    }

    @RegisterForReflection
    public class ChangePassword {
        private String current;
        private String newPassword;
        public void setCurrent(String current) {this.current = current;}
        public void setNewPassword(String newPassword) {this.newPassword = newPassword;}
        public String getCurrent() { return current; }
        public String getNewPassword() { return newPassword; }
        public void apply() {
            user.updatePassword(current, newPassword);
        }
    }

    @Transactional
    public void applyChangePassword() {
        changePassword.apply();
        PrimeFaces.current().dialog().closeDynamic(null);
    }

    public String logout() {
        var session = (HttpSession)FacesContext.getCurrentInstance().getExternalContext().getSession(true);
        session.invalidate();
        FacesContext.getCurrentInstance().getExternalContext().addResponseCookie("JSESSIONID", null, null);
        return "login.xhtml?faces-redirect=true";
    }
}
