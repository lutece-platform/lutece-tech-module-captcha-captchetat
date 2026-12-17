/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.captcha.modules.captchetat.service;

import java.util.List;
import java.util.Map;

import fr.paris.lutece.portal.service.securityheader.IContentSecurityPolicySourceProvider;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Declares to the Content-Security-Policy of the core the sources the CAPTCHA needs: its sound is given to the browser as a
 * <code>data:</code> URI (<code>data:audio/wav;base64,...</code>), refused by a policy without <code>media-src</code> (the default
 * one), which falls back to <code>default-src</code>. The core adds <code>media-src ... data:</code> at run time while the plugin
 * <code>captchetat</code> is enabled, unless the administrator refuses it (System &gt; Security headers).
 */
@ApplicationScoped
public class CaptchEtatContentSecurityPolicySourceProvider implements IContentSecurityPolicySourceProvider
{
    /** Name of the plugin (plugin.xml) */
    public static final String PLUGIN_NAME = "captchetat";

    private static final Map<String, List<String>> SOURCES = Map.of( "media-src", List.of( "data:" ) );

    /**
     * {@inheritDoc}
     */
    @Override
    public String getPluginName( )
    {
        return PLUGIN_NAME;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, List<String>> getSources( )
    {
        return SOURCES;
    }
}
